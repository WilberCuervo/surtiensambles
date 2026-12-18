# Sessions and refresh tokens

## Model and persistence

Each successful login creates an independent `auth_session` with a UUID, user id, creation/absolute-expiration timestamps, last-activity timestamp and controlled revocation metadata. No access JWT or client/device fingerprint is stored with the session. `auth_refresh_token` stores only the SHA-256 hex digest of the opaque refresh token, its session, rotation family, status and timestamps. Each login starts a distinct family; rotation links the consumed digest to the replacement digest.

Refresh tokens are generated from 32 bytes supplied by `SecureRandom` and encoded as unpadded Base64URL. The raw token is returned only in the login/refresh response. It is never persisted or logged. SHA-256 is used as a lookup digest because the input token has 256 bits of cryptographic randomness; it is not used to hash passwords.

## Lifetime and account policy

Required configuration:

| Variable | Policy |
|---|---|
| `SESSION_ABSOLUTE_TTL_DAYS` | Integer from 1 to 365; fixed session lifetime from login |
| `SESSION_REFRESH_TOKEN_TTL_DAYS` | Integer from 1 to the absolute session lifetime; fixed refresh-family lifetime |

No sliding expiry is applied: every replacement keeps the initial refresh-token expiry and cannot extend the absolute session lifetime. There is no inactivity timeout in this phase. Both the user and credential must still be `ACTIVE` at refresh. `RESET_REQUIRED` credentials are ineligible and the associated session/family is revoked. Ineligible refresh failures use the same neutral response as unknown, expired or revoked tokens.

## Rotation and concurrency

Refresh runs inside the configured reactive R2DBC transaction. PostgreSQL locks the presented token row with `SELECT ... FOR UPDATE`, then locks its session row. Rotation also uses a conditional update requiring the old token to remain `ACTIVE` and unexpired. It consumes the old row, inserts the replacement and updates session activity before the transaction commits. A persistence failure rolls back all of these changes.

Two concurrent requests presenting the same refresh token serialize on its row. Only the first can consume it and receive a replacement. A later presentation observes `CONSUMED`, revokes active tokens and sessions for that family in the same transaction, records a warning with only the family UUID and detection time, and returns the neutral `401 INVALID_REFRESH_TOKEN`. Clients should coordinate refresh so only one request per session is in flight; a retry of the old token after a successful rotation is treated as reuse and revokes the family.

## G4 experimental validation

On 2026-12-18, HTTP requests through the real Gateway and `ms-auth` confirmed that logout, explicit session revocation and refresh-token reuse reject subsequent refresh requests with HTTP 401. Two simultaneous rotations returned one HTTP 200 and one HTTP 401, and the replacement refresh token was then rejected. The already-issued access JWT continued to authorize its signed permissions until expiry. Role assignment and removal changed permissions on the next rotation; an older JWT retained its claims until expiry. The isolated G4 access TTL was 25 seconds (`exp - iat`), and the expiry test returned HTTP 401 after that deadline. Deployment TTL remains externally configured, constrained by the existing 1–900 second policy. Immediate JWT revocation would require a separate architectural decision. See [G4 evidence](../../front-embargos/docs/SECURITY_E2E_G4.md).

## Endpoints

- `POST /api/auth/refresh` is public because it authenticates by possession of the refresh token. It accepts only `{ "refreshToken": "..." }` and returns a new access/refresh pair.
- `POST /api/auth/logout` requires a valid access token and a refresh token. It revokes that token's session only when the session belongs to the authenticated subject. Unknown tokens and tokens for another user's session are handled as no-op success.
- `GET /api/auth/sessions` returns the authenticated user's session metadata, never token material.
- `DELETE /api/auth/sessions/{sessionId}` revokes only a session owned by the authenticated subject; a non-owned or unknown session is a no-op.
- `POST /api/auth/logout-all` revokes all active refresh tokens and sessions for the authenticated subject.

Logout and session revocation stop future refreshes. Access JWTs already issued remain accepted until their own configured expiration (at most 900 seconds); immediate access-token revocation is not implemented. No administrative cross-user session-revocation endpoint was added.

## Migration and validation limits

`V3__create_sessions_and_refresh_tokens.sql` adds session and refresh-token tables, foreign keys, controlled state checks, a deferred replacement-digest self-reference, and indexes for user, session and family queries.

AUTH-R (2026-12-18) corrected session and refresh-token creation: the adapters now use explicit `R2dbcEntityTemplate.insert` operations for assigned UUID/digest identifiers. The previous repository `save` operations could select an update for a new identifier; live HTTP tests reproduced missing persisted refresh rows and rejected rotations. Inserts, row locks, conditional updates and revocations use the same R2DBC transaction context. Login timestamps are truncated to PostgreSQL microsecond precision so the fixed refresh expiry returned by subsequent rotations is identical to the original response.

The full V1–V6 migration set passed on a fresh isolated PostgreSQL 17 database. `PostgresAuthHttpIntegrationTest` exercises real controllers, use cases and R2DBC adapters, in addition to the existing JDBC locking test. Two simultaneous HTTP refresh requests produced exactly one 200 and one 401. The presented token remained CONSUMED, the replacement was REVOKED and linked to the original family, and the session was revoked for REFRESH_TOKEN_REUSE; an independent session and another user's session remained active. A deliberately colliding replacement digest verified that consumption and insertion roll back together, retaining the original active token. Expiration, logout ownership, hash-only persistence and recalculation of the RBAC claim were also verified. No grace period or refresh idempotency was added. See [TESTING.md](TESTING.md) for the execution record and remaining integration limits.
