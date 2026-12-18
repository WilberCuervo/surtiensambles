# Database operations

## Architecture

`ms-auth` uses PostgreSQL 17 through Docker Compose for local development. Application reads and writes use reactive R2DBC. Flyway uses the PostgreSQL JDBC driver only to apply versioned schema migrations during application startup; JDBC is not used for business persistence.

When the application runs from Windows or IntelliJ, PostgreSQL is reached through `localhost:5432`. When the application runs as a container on the Compose network, use the service hostname `postgres:5432`. `localhost` inside the application container refers to that container itself.

Compose declares service `postgres` with container name `postgres_auth`, image `postgres:17`, port `5432:5432` and named volume `postgres_data`. With the default Compose project name derived from this directory, the volume is `ms-auth_postgres_data` and the network is `ms-auth_default`. Confirm actual names with Docker before operating on them. The current Compose file also declares an `ms-auth` service pinned to image `ms-auth:1.0`; do not assume it contains current source. Use the current IntelliJ/Maven build or build a fresh image from this directory before running the service in Docker.

## Environment variables

Copy `.env.example` to local `.env` and replace its placeholders. The example intentionally contains no real credentials or keys. Compose reads `.env` for interpolation; Maven and IntelliJ do not automatically load it. Supply the same variables through the IntelliJ run configuration or the shell environment when starting the application outside Compose.

| Variable | Purpose | Local guidance |
| --- | --- | --- |
| `DB_HOST` | PostgreSQL hostname | `localhost` for Windows/IntelliJ; `postgres` for a Compose container |
| `DB_PORT` | PostgreSQL port | Local default `5432` |
| `DB_NAME` | Database name | Local default `authdb` |
| `DB_USER` | Database user | Local environment is expected to use `admin`; set explicitly |
| `DB_PASSWORD` | Database password | Mandatory; the reported local environment uses `admin`, but do not copy that development value to shared or production environments |
| `JWT_ISSUER` | JWT issuer claim | Mandatory, environment-specific identifier |
| `JWT_AUDIENCE` | JWT audience claim | Mandatory, environment-specific identifier |
| `JWT_ALGORITHM` | JWT signing algorithm | Mandatory; current configuration expects `RS256` |
| `JWT_ACCESS_TTL_SECONDS` | Access token lifetime | Mandatory; configure a short lifetime within the application's validated range |
| `JWT_PRIVATE_KEY_BASE64` | Base64 encoded signing key | Mandatory secret; use a protected local key source and a production secret manager/deployment secret |
| `JWT_PUBLIC_KEY_BASE64` | Base64 encoded verification key | Mandatory configuration; must correspond to the signing key |
| `SESSION_ABSOLUTE_TTL_DAYS` | Maximum session lifetime | Mandatory; validate against `SessionProperties` limits |
| `SESSION_REFRESH_TOKEN_TTL_DAYS` | Refresh token lifetime | Mandatory; must not exceed absolute session lifetime |

No private key, production key, or password belongs in this document or in Git. The application YAMLs require JWT and session values; missing values prevent safe application startup. Database host defaults differ between the base and Docker profiles, so set `DB_HOST` explicitly for the chosen runtime.

## Initial setup

1. Check that Docker Desktop is running and that `docker version` and `docker compose version` succeed.
2. From the `ms-auth` directory, validate Compose syntax with `docker compose config --quiet`. This checks configuration without printing resolved secret values.
3. Start only PostgreSQL with `docker compose up -d postgres`.
4. Check status with `docker compose ps postgres`, then readiness with `docker exec postgres_auth pg_isready -U admin -d authdb`. A ready server reports that it accepts connections.
5. Verify the selected database and role without selecting or printing credentials: `docker exec postgres_auth psql -U admin -d authdb -Atc "select current_database(), current_user;"`.
6. For an IntelliJ run, use the current source and configure the variables above with `DB_HOST=localhost`. Do not start the Compose `ms-auth:1.0` image unless it has been freshly built from the current source. Alternatively, start from the project with `./mvnw spring-boot:run` on Unix or `.\mvnw.cmd spring-boot:run` in PowerShell, after setting the full environment.
7. Check service startup with `docker compose logs --tail=100 postgres` for PostgreSQL or `docker compose logs --tail=200 ms-auth` only when a current application container is running. For a local Maven/IntelliJ process, inspect that process's console output.

The expected local development values (`authdb`, `admin`, `admin`, port `5432`) must be checked against the actual `.env` and Docker state before relying on them. Do not print the `.env` file or expanded Compose configuration to a shared log or report.

## Flyway migration lifecycle

Migrations live in `src/main/resources/db/migration` and are applied in ascending version order:

| Version | File | Purpose |
| --- | --- | --- |
| 1 | `V1__create_identity_schema.sql` | Identity and credential schema, including safe legacy shape handling |
| 2 | `V2__create_rbac_schema.sql` | Generic role and permission schema |
| 3 | `V3__create_sessions_and_refresh_tokens.sql` | Sessions and refresh-token persistence |
| 4 | `V4__create_password_reset_tokens.sql` | One-time password-reset token digests and state |

The application configuration enables Flyway at startup, points it at `classpath:db/migration`, and supplies a JDBC URL built from the DB variables. Business persistence continues through R2DBC. Flyway records applied versions/checksums in `flyway_schema_history`; inspect it with:

```powershell
docker exec postgres_auth psql -U admin -d authdb -c "SELECT installed_rank, version, description, success FROM flyway_schema_history ORDER BY installed_rank;"
```

The configured `baseline-on-migrate: true` means Flyway may baseline a non-empty schema that has no Flyway history; `baseline-version: 0` records that starting point as version 0, after which versioned migrations 1 onward may run. An empty schema normally receives the migrations directly. This behavior does not prove that an existing schema is compatible: review its actual objects and history before startup. The setting is convenient for legacy adoption but increases the risk of baselining an unexpected schema. The migrations themselves include checks intended to stop on certain incompatible legacy data.

Never edit a migration that has been applied in any environment. Add the next version and migrate forward. If startup reports a checksum mismatch, determine which file was changed and whether the version was applied; do not repair history or delete schema objects blindly. If a migration fails, preserve the database, inspect the exact SQL error, schema and `flyway_schema_history`, and fix forward with a new migration where appropriate. This repository has no separate Flyway CLI/plugin workflow; application startup is the configured migration trigger.

## Operational commands

Run from this project directory:

```powershell
# Start only PostgreSQL
docker compose up -d postgres

# Stop PostgreSQL while retaining its data volume
docker compose stop postgres

# View PostgreSQL logs
docker compose logs --tail=200 postgres

# Open an interactive psql session
docker exec -it postgres_auth psql -U admin -d authdb

# Check current database, user, and migration history
docker exec postgres_auth psql -U admin -d authdb -c "SELECT current_database(), current_user;"
docker exec postgres_auth psql -U admin -d authdb -c "SELECT installed_rank, version, description, success FROM flyway_schema_history ORDER BY installed_rank;"

# Restart the current local app from IntelliJ/Maven after configuring environment variables
.\mvnw.cmd spring-boot:run

# Inspect volume metadata; do not remove the volume as part of routine shutdown
docker volume inspect ms-auth_postgres_data
```

If Compose reports a different volume name, inspect `docker compose config --volumes` and `docker volume ls`; do not guess at or delete a volume. The configured service image is pinned to `ms-auth:1.0`, so `docker compose restart ms-auth` is appropriate only after confirming that container is the desired current build.

## Persistence and backups

`ms-auth_postgres_data` is the named persistent PostgreSQL data volume. `docker compose stop` stops the container while preserving it. Removing a container also normally leaves a named volume, but `docker compose down -v` removes Compose-managed volumes and destroys the local database contents. Do not use it as routine cleanup.

For a local logical backup, write the custom-format dump inside the container and copy it out. Use a unique destination and protect the resulting file because it contains identity data:

```powershell
docker exec postgres_auth pg_dump -U admin -d authdb -Fc -f /tmp/authdb-local.dump
docker cp postgres_auth:/tmp/authdb-local.dump .\authdb-local.dump
```

To validate a backup without overwriting the active database, create a separate test database, copy the dump into the container, and restore there:

```powershell
docker exec postgres_auth createdb -U admin authdb_restore_test
docker cp .\authdb-local.dump postgres_auth:/tmp/authdb-local.dump
docker exec postgres_auth pg_restore -U admin -d authdb_restore_test /tmp/authdb-local.dump
```

This procedure was documented but not executed against the current database in this environment. Store backups securely, define retention, and verify recovery in an isolated environment. Avoid `--clean` when testing a restore; it can drop objects in the selected target database.

## Troubleshooting

- **Missing `.env` or variables:** `.env` is used by Compose only when present. Use `.env.example` as a placeholder template and populate local values privately. IntelliJ/Maven need environment variables set in their run configuration or shell.
- **PostgreSQL not ready:** inspect `docker compose ps postgres` and `docker compose logs postgres`; wait for readiness with `pg_isready`. Do not repeatedly restart a container while initialization is still running.
- **Port 5432 already in use:** identify the local process/container using the port. Do not stop an unrelated database without understanding its use. Change the Compose host-side port only as an explicit local configuration change and set the application's `DB_PORT` to match.
- **R2DBC connection errors:** verify `DB_HOST`, `DB_PORT`, database, user, and password. Use `localhost` from Windows/IntelliJ and `postgres` from a Compose network container. Confirm `pg_isready` and the PostgreSQL logs.
- **Flyway JDBC connection errors:** compare the Flyway URL/user/password in `application.yaml` or `application-docker.yaml` with the R2DBC variables. The JDBC driver is required at runtime for migrations.
- **Invalid RSA/JWT configuration:** check that the base64 values decode to the expected PEM key material and that the public key pairs with the private key. Never paste key contents into logs, tickets, or reports. Rotate a key if it was exposed.
- **Migration checksum or ordering failures:** inspect `flyway_schema_history`, migration file names, and the exact Flyway error. Do not alter applied files or delete history rows as a shortcut.
- **Volume permission or initialization errors:** inspect Docker Desktop/WSL storage state and PostgreSQL logs. Do not remove the volume to clear the error; first take a backup if the data is readable and diagnose the mounted volume.

## Deployment readiness and validation record

### Statically reviewed

- Source inspection confirmed the configured PostgreSQL 17 Compose image, service and current volume declaration.
- The migration directory was inspected; versions 1 through 4 are present in order.
- Migration 4 was reviewed statically for PostgreSQL syntax, primary/foreign keys, unique token-digest identity, expiry, consumption and indexes.
- The application configuration was inspected for R2DBC and Flyway JDBC settings.

### Historical environment limitations (before AUTH-R)

- Docker is unavailable on `PATH` here. Therefore `docker compose ps`, Compose validation, `pg_isready`, `psql`, volume inspection and live PostgreSQL/Flyway execution could not be run. No database migration success is claimed.
- The `.env` file was not read or printed. Actual runtime values and the running database/container state could not be confirmed.
- A production database, restore drill, concurrent token-consumption behavior against PostgreSQL, and backup recovery were not tested.

### AUTH-R validation (2026-12-18)

- WSL Ubuntu exposed Docker and the cached PostgreSQL 17 image. The existing local `postgres_auth` container and its volume/database were preserved. A separate disposable container `surtiensambles-auth-r-it-20261218` was created on loopback port 55432 with independently generated test credentials. The final run used the empty database `auth_r_it_cert_20261218`; never reuse an existing business database for these tests.
- Flyway applied all six migrations to the empty database, without baseline-on-migrate. The other integration tests applied V1–V6 and V5 in dedicated generated schemas. JDBC was used for migrations and the existing SQL lock test; the HTTP integration exercise used actual R2DBC repositories, `TransactionalOperator` and `R2dbcEntityTemplate` inserts.
- The concurrent refresh test observed a 200 and a 401, with the original token consumed and its replacement/session revoked. Another session of the same user and another user's session remained active. A duplicate digest insertion forced rollback, leaving the original refresh row active with no consumption or replacement timestamp/link. All eight PostgreSQL integration cases passed.
- Compose syntax was checked with dummy environment variables only; the business Compose stack was not started. The deployment and recovery limitations below still apply. See [TESTING.md](TESTING.md) for the command and output record.

### Production prerequisites

- Configure a real email or SMS reset-delivery adapter using a verified user channel. The current delivery adapter deliberately fails closed and the recovery use case returns a neutral response; reset requests are not end-to-end operational until a real provider is configured. The token is never returned by the API.
- Set production database credentials and JWT key material through a secret manager or deployment secrets. Use TLS and deployment-appropriate database network controls.
- Review the baseline-on-migrate policy against each target schema and confirm all migration versions/checksums.
- Run migrations and integration tests against a disposable PostgreSQL 17 instance, validate restore procedures, and exercise concurrent reset-token consumption before production rollout.
- Access JWTs are stateless and may remain valid until their configured expiry even after credential changes revoke sessions and refresh tokens.
