package com.empresarial.auth.infrastructure;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.*;
import java.time.Instant;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/** Opt-in PostgreSQL 17 checks. The migration runs only in a generated temporary schema. */
@EnabledIfEnvironmentVariable(named = "MSAUTH_PG_IT", matches = "true")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PostgresV5IntegrationTest {
    @Test
    @Order(1)
    void reportsAuthDbFlywayV5StateReadOnly() throws Exception {
        try (Connection connection = connect()) {
            connection.setReadOnly(true);
            String database;
            int version;
            try (Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery("SELECT current_database(), current_setting('server_version_num')::int")) {
                assertTrue(rs.next());
                database = rs.getString(1);
                version = rs.getInt(2);
            }
            assertEquals(System.getenv().getOrDefault("DB_NAME", "authdb"), database);
            assertTrue(version >= 170000 && version < 180000, "PostgreSQL 17 is required");

            boolean applied = false;
            try (Statement statement = connection.createStatement();
                 ResultSet relation = statement.executeQuery("SELECT to_regclass('public.flyway_schema_history') IS NOT NULL")) {
                relation.next();
                if (relation.getBoolean(1)) {
                    try (ResultSet history = statement.executeQuery("SELECT EXISTS (SELECT 1 FROM public.flyway_schema_history WHERE version='5' AND success)")) {
                        history.next();
                        applied = history.getBoolean(1);
                    }
                }
            }
            System.out.printf("[PG-IT] database=%s postgres_major=%d flyway_v5_applied=%s%n",
                    database, version / 10000, applied);
        }
    }

    @Test
    @Order(2)
    void flywayAppliesV5AndPostgresEnforcesOneTimeUseInIsolatedSchema() throws Exception {
        String schema = "mfa_it_" + UUID.randomUUID().toString().replace("-", "");
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            statement.execute("CREATE TABLE " + schema + ".usuario (id BIGINT PRIMARY KEY)");
        }
        try {
            Flyway flyway = Flyway.configure()
                    .dataSource(jdbcUrl(), System.getenv("DB_USER"), System.getenv("DB_PASSWORD"))
                    .schemas(schema).defaultSchema(schema)
                    .baselineOnMigrate(true).baselineVersion("4")
                    .target("5").locations("classpath:db/migration").load();
            flyway.migrate();
            assertTrue(java.util.Arrays.stream(flyway.info().applied())
                    .anyMatch(m -> "5".equals(m.getVersion().getVersion()) && m.getState().isApplied()));

            try (Connection connection = connect(); Statement statement = connection.createStatement()) {
                statement.execute("SET search_path TO " + schema);
                assertEquals(2, scalar(statement, "SELECT count(*) FROM pg_constraint c JOIN pg_class r ON r.oid=c.conrelid JOIN pg_namespace n ON n.oid=r.relnamespace WHERE n.nspname='" + schema + "' AND c.contype='f' AND r.relname IN ('auth_mfa_challenge','email_verification_token')"));
                assertTrue(scalar(statement, "SELECT count(*) FROM pg_indexes WHERE schemaname='" + schema + "' AND tablename IN ('auth_mfa_challenge','email_verification_token')") >= 4);
                statement.execute("INSERT INTO usuario(id) VALUES (7)");
                Instant now = Instant.now();
                try (PreparedStatement insert = connection.prepareStatement("INSERT INTO auth_mfa_challenge(id,user_id,otp_hash,created_at,expires_at) VALUES (?,?,?,?,?)")) {
                    insert.setObject(1, UUID.randomUUID()); insert.setLong(2, 7); insert.setString(3, "a".repeat(64));
                    insert.setTimestamp(4, Timestamp.from(now.minusSeconds(1))); insert.setTimestamp(5, Timestamp.from(now.plusSeconds(60)));
                    insert.executeUpdate();
                }
                UUID challenge = latestChallenge(connection);
                assertEquals(7, consumeChallenge(connection, challenge, now));
                assertEquals(-1, consumeChallenge(connection, challenge, now));

                try (PreparedStatement insert = connection.prepareStatement("INSERT INTO email_verification_token(token_hash,user_id,created_at,expires_at) VALUES (?,?,?,?)")) {
                    insert.setString(1, "b".repeat(64)); insert.setLong(2, 7);
                    insert.setTimestamp(3, Timestamp.from(now.minusSeconds(1))); insert.setTimestamp(4, Timestamp.from(now.plusSeconds(60)));
                    insert.executeUpdate();
                }
                assertEquals(7, consumeEmailToken(connection, "b".repeat(64), now));
                assertEquals(-1, consumeEmailToken(connection, "b".repeat(64), now));
                assertEquals(-1, consumeExpiredChallenge(connection, now));
            }
        } finally {
            // Drops only the uniquely named schema created above; authdb and its other schemas remain untouched.
            try (Connection connection = connect(); Statement statement = connection.createStatement()) {
                statement.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
            }
        }
    }

    private static int scalar(Statement statement, String sql) throws SQLException {
        try (ResultSet rs=statement.executeQuery(sql)) { assertTrue(rs.next()); return rs.getInt(1); }
    }
    private static UUID latestChallenge(Connection c) throws SQLException {
        try (Statement s=c.createStatement(); ResultSet rs=s.executeQuery("SELECT id FROM auth_mfa_challenge LIMIT 1")) { assertTrue(rs.next()); return (UUID)rs.getObject(1); }
    }
    private static int consumeChallenge(Connection c, UUID id, Instant now) throws SQLException {
        try (PreparedStatement s=c.prepareStatement("UPDATE auth_mfa_challenge SET consumed_at=? WHERE id=? AND consumed_at IS NULL AND expires_at>? AND attempts<5 RETURNING user_id")) {
            s.setTimestamp(1,Timestamp.from(now)); s.setObject(2,id); s.setTimestamp(3,Timestamp.from(now));
            try (ResultSet rs=s.executeQuery()) { return rs.next()?rs.getInt(1):-1; }
        }
    }
    private static int consumeEmailToken(Connection c, String hash, Instant now) throws SQLException {
        try (PreparedStatement s=c.prepareStatement("UPDATE email_verification_token SET consumed_at=? WHERE token_hash=? AND consumed_at IS NULL AND expires_at>? RETURNING user_id")) {
            s.setTimestamp(1,Timestamp.from(now)); s.setString(2,hash); s.setTimestamp(3,Timestamp.from(now));
            try (ResultSet rs=s.executeQuery()) { return rs.next()?rs.getInt(1):-1; }
        }
    }
    private static int consumeExpiredChallenge(Connection c, Instant now) throws SQLException {
        UUID id=UUID.randomUUID();
        try (PreparedStatement insert=c.prepareStatement("INSERT INTO auth_mfa_challenge(id,user_id,otp_hash,created_at,expires_at) VALUES (?,?,?,?,?)")) {
            insert.setObject(1,id); insert.setLong(2,7); insert.setString(3,"c".repeat(64));
            insert.setTimestamp(4,Timestamp.from(now.minusSeconds(10))); insert.setTimestamp(5,Timestamp.from(now.minusSeconds(1))); insert.executeUpdate();
        }
        return consumeChallenge(c,id,now);
    }
    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(jdbcUrl(),System.getenv("DB_USER"),System.getenv("DB_PASSWORD"));
    }
    private static String jdbcUrl() {
        return "jdbc:postgresql://" + System.getenv().getOrDefault("DB_HOST","localhost") + ":"
                + System.getenv().getOrDefault("DB_PORT","5432") + "/" + System.getenv().getOrDefault("DB_NAME","authdb");
    }
}
