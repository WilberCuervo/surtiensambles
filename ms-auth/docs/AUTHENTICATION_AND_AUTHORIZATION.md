# Authentication and authorization

## Login behavior

`POST /api/auth/login` normalizes username with the existing `Username` value object, finds the identity and credential, and checks the password through `PasswordHasher` on a bounded-elastic scheduler. It then checks both account and credential state. Unknown users, missing credentials, invalid passwords, malformed stored hashes, and ineligible account states return the same `401 INVALID_CREDENTIALS` response. Passwords and hashes are not logged or returned.

Only an `ACTIVE` user with an `ACTIVE` credential receives tokens. The use case obtains current effective permission codes through the RBAC application port. The response preserves the existing `token` field and includes access-token metadata, the initial opaque `refreshToken`, its expiry, and `sessionId`. Clients must keep refresh tokens confidential and send them only to refresh/logout routes.

## Access JWT contract

Tokens use **RS256 only** with RSA keys of at least 2048 bits. At startup `ms-auth` parses the external PKCS#8 private key and X.509 public key, then checks that the pair matches. Startup fails if keys or required properties are absent, malformed, mismatched, too short, or if the algorithm is not `RS256`.

Claims:

- `iss`: configured issuer.
- `aud`: configured audience.
- `sub`: stable positive `Usuario.id` as a decimal string.
- `iat`, `exp`: configured issuance and expiration instants.
- `jti`: random UUID for token identification; it is not a session id.
- `permissions`: current effective permission codes, normalized and deduplicated.

The validator checks compact-token structure, the explicit algorithm, signature, issuer, audience, timestamps, subject, token id, and permission claim format. Authorities are created directly from validated permission codes; `ROLE_MANAGE` remains `ROLE_MANAGE`, with no automatic prefix. The token contains no username, email, password, password hash, role object, credential, or database object.

## Required environment configuration

Supply these values through deployment secrets/environment configuration. Key values are Base64 encoded DER, not PEM text:

| Variable | Meaning |
|---|---|
| `JWT_ISSUER` | Exact token issuer expected by consumers |
| `JWT_AUDIENCE` | Exact consumer audience |
| `JWT_ALGORITHM` | Must be `RS256` |
| `JWT_ACCESS_TTL_SECONDS` | Integer from 1 through 900 seconds |
| `JWT_PRIVATE_KEY_BASE64` | PKCS#8 RSA private key encoded as Base64 DER |
| `JWT_PUBLIC_KEY_BASE64` | Matching SubjectPublicKeyInfo RSA public key encoded as Base64 DER |

No JWT key or fallback production secret is committed. Local development must provide a separately generated key pair through local environment configuration; do not reuse development keys in production. Key rotation requires deploying the matching pair together. Because the validator has one configured public key, replacing it immediately invalidates tokens signed by the previous key.

The previous HMAC/HS256 tokens are intentionally incompatible with this RS256 validator. Users must authenticate again after deployment; do not attempt to convert or accept legacy tokens.

## Routes and authority policy

Only `POST /api/auth/register` and `POST /api/auth/login` are public. `/api/auth/profile` and `/api/users/me` require a valid token and use its subject for identity selection. All other routes require a valid token and method-level permission authorization:

- Roles: `ROLE_READ` for reads, `ROLE_MANAGE` for create/update/deactivate.
- Permissions and role-permission links: `PERMISSION_READ` for reads, `PERMISSION_MANAGE` for mutation.
- Another user's authorization view: `USER_READ`.
- User-role assignment/revocation: `USER_ROLE_MANAGE`.

These codes are policy constants, not a seeded catalog. Request data and arbitrary headers never grant authorities. Authentication failures return 401; authenticated requests missing the required permission return 403. Both preserve a validated or newly generated `X-Correlation-Id`.

Provision the first authorized operator through a controlled DBA procedure, not an API: verify the identity, obtain two-person approval, and apply an audited transaction to create/link permissions and assign the role. Review the result independently. No bootstrap account, automatic role, or backdoor endpoint is provided.

## Permission changes and deferred capabilities

New access tokens read current persisted effective permissions, including during refresh. Existing access tokens are stateless and retain their signed permissions until expiration, so revocation is bounded by the configured maximum lifetime of 15 minutes; logout does not invalidate an already issued access JWT. Immediate access-token revocation would require an additional online token/session version check or a denylist. Refresh tokens and server-side sessions are described in [SESSIONS_REFRESH_TOKENS.md](SESSIONS_REFRESH_TOKENS.md). Account lockout, rate limiting, and MFA remain out of scope.
