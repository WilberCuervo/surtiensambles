# Password management

## Password policy and credential states

Self-service changes and recovery resets require at least 12 characters and no more than 72 UTF-8 bytes, matching BCrypt's input limit. Password hashes are produced and verified only through the `PasswordHasher` port. Passwords and hashes are not returned or logged.

`ACTIVE` credentials may change or recover their password. `RESET_REQUIRED` credentials may complete password replacement and become `ACTIVE`. `DISABLED` credentials are not changed by either flow. A successful password replacement updates `password_changed_at` and `updated_at`; account status must also be `ACTIVE`.

## Endpoints

- `POST /api/auth/password/change` is authenticated. The principal supplies the user identity; the body contains only `currentPassword` and `newPassword`. It verifies the current password, rejects reuse of the current password, stores the new hash, and revokes all refresh sessions.
- `POST /api/auth/password/recovery` is public. It accepts an email address and returns the same neutral message for eligible, unknown, unverified, disabled-account, or disabled-credential identities. It creates a reset token only for an active account with a verified email and a non-disabled credential.
- `POST /api/auth/password/reset` is public. It accepts a one-time token and new password. Unknown, expired, consumed, ineligible, or invalid requests have a normalized failure response.

Reset tokens contain 256 random bits, are persisted only as lowercase SHA-256 digests, expire after 30 minutes, and are consumed using one conditional database update that returns the owner only when the token is still unused and unexpired. Consumption, credential update and session revocation participate in the reactive transaction. A failed credential update or eligibility check rolls token consumption back.

## Delivery and remaining access tokens

Recovery delivery is abstracted by `PasswordResetNotificationPort`. The current adapter is an explicit unavailable-provider placeholder and fails closed. The recovery API suppresses provider failures to preserve a neutral response, so requests cannot currently complete end to end and a reset message is not delivered. Configure a real email or SMS adapter for a verified address before enabling this capability operationally. The raw reset token is never returned from the API.

Password changes and recovery call the existing session use case to revoke active sessions and their refresh tokens under the existing transaction policy. This prevents future refreshes. Already-issued stateless access JWTs may remain valid until their configured expiration.
