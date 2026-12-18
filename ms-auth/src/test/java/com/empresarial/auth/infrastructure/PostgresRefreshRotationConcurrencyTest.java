package com.empresarial.auth.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * Opt-in PostgreSQL check for the row-lock/conditional-update invariant used by refresh rotation.
 * It exercises the repository SQL semantics in a generated schema, not the full WebFlux/R2DBC service path.
 */
@EnabledIfEnvironmentVariable(named = "MSAUTH_PG_IT", matches = "true")
class PostgresRefreshRotationConcurrencyTest {
    @Test
    void concurrentReuseAfterRotationRevokesActiveFamilyAndSession() throws Exception {
        String schema = "refresh_it_" + UUID.randomUUID().toString().replace("-", "");
        UUID sessionId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        String oldHash = "a".repeat(64);
        String replacementHash = "b".repeat(64);
        Instant now = Instant.now();

        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            int version;
            try (ResultSet rs = statement.executeQuery("SELECT current_setting('server_version_num')::int")) {
                assertTrue(rs.next());
                version = rs.getInt(1);
            }
            assertTrue(version >= 170000 && version < 180000, "PostgreSQL 17 is required");
            statement.execute("CREATE SCHEMA \"" + schema + "\"");
        }

        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Flyway.configure().dataSource(jdbcUrl(), System.getenv("DB_USER"), System.getenv("DB_PASSWORD"))
                    .schemas(schema).defaultSchema(schema).target("6").locations("classpath:db/migration")
                    .load().migrate();
            seed(schema, sessionId, familyId, oldHash, replacementHash, now);

            CountDownLatch oldRowLocked = new CountDownLatch(1);
            CountDownLatch secondRefreshAttempting = new CountDownLatch(1);
            Future<String> first = workers.submit(() -> rotate(schema, oldHash, replacementHash, now,
                    oldRowLocked, secondRefreshAttempting));
            Future<String> second = workers.submit(() -> replay(schema, oldHash, familyId, sessionId, now,
                    oldRowLocked, secondRefreshAttempting));

            assertEquals("ROTATED", first.get(10, TimeUnit.SECONDS));
            assertEquals("REPLAY_REVOKED", second.get(10, TimeUnit.SECONDS));
            assertEquals(0, activeFamilyRows(schema, familyId));
            assertEquals("CONSUMED", tokenStatus(schema, oldHash));
            assertEquals("REVOKED", tokenStatus(schema, replacementHash));
            assertEquals("REVOKED:REFRESH_TOKEN_REUSE", sessionState(schema, sessionId));
        } finally {
            workers.shutdownNow();
            try (Connection connection = connect(); Statement statement = connection.createStatement()) {
                statement.execute("DROP SCHEMA IF EXISTS \"" + schema + "\" CASCADE");
            }
        }
    }

    private static void seed(String schema, UUID sessionId, UUID familyId, String oldHash,
            String replacementHash, Instant now) throws SQLException {
        try (Connection connection = connect()) {
            setSchema(connection, schema);
            try (PreparedStatement user = connection.prepareStatement(
                    "INSERT INTO usuario(id, username, email, status, email_verified_at, created_at, updated_at) VALUES (1, ?, ?, 'ACTIVE', ?, ?, ?)")) {
                user.setString(1, "refresh-lab"); user.setString(2, "refresh-lab@example.test");
                user.setTimestamp(3, Timestamp.from(now)); user.setTimestamp(4, Timestamp.from(now));
                user.setTimestamp(5, Timestamp.from(now)); user.executeUpdate();
            }
            try (PreparedStatement session = connection.prepareStatement(
                    "INSERT INTO auth_session(id,user_id,status,created_at,expires_at,last_activity_at) VALUES (?,1,'ACTIVE',?,?,?)")) {
                session.setObject(1, sessionId); session.setTimestamp(2, Timestamp.from(now));
                session.setTimestamp(3, Timestamp.from(now.plusSeconds(3600))); session.setTimestamp(4, Timestamp.from(now));
                session.executeUpdate();
            }
            insertToken(connection, oldHash, sessionId, familyId, now);
            insertToken(connection, replacementHash, sessionId, familyId, now);
        }
    }

    private static void insertToken(Connection connection, String hash, UUID sessionId, UUID familyId,
            Instant now) throws SQLException {
        try (PreparedStatement token = connection.prepareStatement(
                "INSERT INTO auth_refresh_token(token_hash,session_id,family_id,status,created_at,expires_at) VALUES (?,?,?,'ACTIVE',?,?)")) {
            token.setString(1, hash); token.setObject(2, sessionId); token.setObject(3, familyId);
            token.setTimestamp(4, Timestamp.from(now)); token.setTimestamp(5, Timestamp.from(now.plusSeconds(3600)));
            token.executeUpdate();
        }
    }

    private static String rotate(String schema, String oldHash, String replacementHash, Instant now,
            CountDownLatch oldRowLocked, CountDownLatch secondRefreshAttempting) throws Exception {
        try (Connection connection = connect()) {
            setSchema(connection, schema); connection.setAutoCommit(false);
            assertEquals("ACTIVE", lockToken(connection, oldHash));
            oldRowLocked.countDown();
            assertTrue(secondRefreshAttempting.await(5, TimeUnit.SECONDS));
            try (PreparedStatement update = connection.prepareStatement(
                    "UPDATE auth_refresh_token SET status='CONSUMED',consumed_at=?,replaced_by_hash=? WHERE token_hash=? AND status='ACTIVE' AND expires_at>?")) {
                update.setTimestamp(1, Timestamp.from(now)); update.setString(2, replacementHash);
                update.setString(3, oldHash); update.setTimestamp(4, Timestamp.from(now));
                assertEquals(1, update.executeUpdate());
            }
            connection.commit();
            return "ROTATED";
        }
    }

    private static String replay(String schema, String oldHash, UUID familyId, UUID sessionId, Instant now,
            CountDownLatch oldRowLocked, CountDownLatch secondRefreshAttempting) throws Exception {
        assertTrue(oldRowLocked.await(5, TimeUnit.SECONDS));
        try (Connection connection = connect()) {
            setSchema(connection, schema); connection.setAutoCommit(false);
            secondRefreshAttempting.countDown();
            String status = lockToken(connection, oldHash);
            if (!"CONSUMED".equals(status)) throw new AssertionError("Expected consumed token after row lock, got " + status);
            try (PreparedStatement revokeTokens = connection.prepareStatement(
                    "UPDATE auth_refresh_token SET status='REVOKED',revoked_at=? WHERE family_id=? AND status='ACTIVE'")) {
                revokeTokens.setTimestamp(1, Timestamp.from(now)); revokeTokens.setObject(2, familyId);
                revokeTokens.executeUpdate();
            }
            try (PreparedStatement revokeSession = connection.prepareStatement(
                    "UPDATE auth_session SET status='REVOKED',revoked_at=?,revocation_reason='REFRESH_TOKEN_REUSE' WHERE id IN (SELECT DISTINCT session_id FROM auth_refresh_token WHERE family_id=?) AND status='ACTIVE'")) {
                revokeSession.setTimestamp(1, Timestamp.from(now)); revokeSession.setObject(2, familyId);
                assertEquals(1, revokeSession.executeUpdate());
            }
            connection.commit();
            return "REPLAY_REVOKED";
        }
    }

    private static String lockToken(Connection connection, String hash) throws SQLException {
        try (PreparedStatement select = connection.prepareStatement(
                "SELECT status FROM auth_refresh_token WHERE token_hash=? FOR UPDATE")) {
            select.setString(1, hash);
            try (ResultSet rs = select.executeQuery()) { return rs.next() ? rs.getString(1) : "MISSING"; }
        }
    }

    private static int activeFamilyRows(String schema, UUID familyId) throws SQLException {
        return scalar(schema, "SELECT count(*) FROM auth_refresh_token WHERE family_id='" + familyId + "' AND status='ACTIVE'");
    }

    private static String tokenStatus(String schema, String hash) throws SQLException {
        try (Connection connection = connect()) {
            setSchema(connection, schema);
            try (PreparedStatement select = connection.prepareStatement("SELECT status FROM auth_refresh_token WHERE token_hash=?")) {
                select.setString(1, hash);
                try (ResultSet rs = select.executeQuery()) { assertTrue(rs.next()); return rs.getString(1); }
            }
        }
    }

    private static String sessionState(String schema, UUID id) throws SQLException {
        try (Connection connection = connect()) {
            setSchema(connection, schema);
            try (PreparedStatement select = connection.prepareStatement("SELECT status || ':' || revocation_reason FROM auth_session WHERE id=?")) {
                select.setObject(1, id);
                try (ResultSet rs = select.executeQuery()) { assertTrue(rs.next()); return rs.getString(1); }
            }
        }
    }

    private static int scalar(String schema, String query) throws SQLException {
        try (Connection connection = connect()) {
            setSchema(connection, schema);
            try (Statement statement = connection.createStatement(); ResultSet rs = statement.executeQuery(query)) {
                assertTrue(rs.next()); return rs.getInt(1);
            }
        }
    }

    private static void setSchema(Connection connection, String schema) throws SQLException {
        try (Statement statement = connection.createStatement()) { statement.execute("SET search_path TO \"" + schema + "\""); }
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(jdbcUrl(), System.getenv("DB_USER"), System.getenv("DB_PASSWORD"));
    }

    private static String jdbcUrl() {
        return "jdbc:postgresql://" + System.getenv().getOrDefault("DB_HOST", "localhost") + ":"
                + System.getenv().getOrDefault("DB_PORT", "5432") + "/" + System.getenv().getOrDefault("DB_NAME", "authdb");
    }
}
