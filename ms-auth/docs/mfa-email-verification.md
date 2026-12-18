# MFA and email verification

## Behavior and compatibility

New registrations are persisted as `PENDING_VERIFICATION`, with no `email_verified_at` timestamp. Existing rows are not changed by V5; existing active users keep their current status and login behavior. A valid independent email verification token sets `email_verified_at` and promotes only a `PENDING_VERIFICATION` account to `ACTIVE`. It does not reactivate disabled or deleted accounts. Password recovery tokens are not reused.

Email verification is requested through `POST /api/auth/email/verification` and confirmed through `POST /api/auth/email/verification/confirm`. The request endpoint has the same accepted response for unknown and known addresses. Token persistence stores only the token hash; confirmation consumes the token and updates the user in a reactive transaction.

MFA is controlled by `MFA_ENABLED` and defaults to disabled for compatibility. When enabled, successful password authentication returns a challenge identifier and no access or refresh token. `POST /api/auth/mfa/verify` validates and consumes an OTP before reloading the account and credential, recalculating effective permissions and creating a session. `POST /api/auth/mfa/resend` uses the same challenge and enforces a resend cap. MFA currently delivers by email; SMS is not configured.

## Storage and security

V5 adds `auth_mfa_challenge` and `email_verification_token`; existing migrations are unchanged. OTP verifiers use HMAC-SHA-256 with `OTP_PEPPER`; email verification uses the existing secure random token generator and persists only its digest. Challenge consumption and attempt/resend counters use conditional PostgreSQL updates, so only one concurrent request can consume a challenge.

Security events are emitted through `AuditPort` to structured application logs with event names and optional user IDs only. SMTP sends are performed on bounded elastic workers with a ten-second timeout. The default `MAIL_ENABLED=false` prevents delivery until external SMTP settings are provided.

AUTH-R (2026-12-18) defers both template loading and the blocking JavaMail call to bounded elastic workers. Disabled delivery, rendering failures, provider failures and timeouts return the same sanitized `NotificationDeliveryException`. Verification and MFA defer notification and success-audit invocation until prerequisite persistence or delivery completes; failed resend is audited as `MFA_DELIVERY_FAILED`. A successful send means JavaMail accepted the submission for processing, not proof that the recipient received it. Tests use a mocked JavaMailSender with the real adapter; no real SMTP connection or email is required.

## Configuration

Set `MAIL_ENABLED=true`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_SMTP_AUTH`, `MAIL_STARTTLS`, and/or `MAIL_SSL` according to the mail provider. `EMAIL_VERIFICATION_BASE_URL` is optional; without it, the verification message contains a token for the confirmation API. Set `EMAIL_VERIFICATION_TTL_SECONDS` to change the default 24-hour expiry.

For MFA, set `MFA_ENABLED=true`, `OTP_PEPPER` to a random value with at least 32 characters, and optionally `MFA_OTP_TTL_SECONDS` (default 300), `MFA_MAX_ATTEMPTS` (default 5), and `MFA_MAX_RESENDS` (default 3). SMTP credentials and OTP pepper must be injected through the deployment environment or secret manager, never committed.

The Compose service explicitly forwards these optional variables, including SMTP connection/read/write timeouts; the example environment defaults to disabled delivery and MFA, with empty credentials. AUTH-R validated Compose syntax using dummy values. Test configuration disables the mail health probe when `JavaMailSender` is mocked. Password recovery retains its existing unavailable-notification adapter and neutral HTTP response, deferring delivery until token persistence succeeds. End-to-end recovery with a real provider remains pending.

## Constraints and rollback

SMTP is implemented but requires a configured provider. No SMS adapter/provider is active. V5 is additive and does not rewrite V1–V4. Rollback should disable MFA and email verification entry points at deployment level and use a forward migration if schema correction is needed; do not drop tables containing outstanding tokens during rollback.
