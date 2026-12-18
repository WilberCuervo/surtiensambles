# Account authentication protection

`ms-auth` now limits consecutive failed authentication attempts per existing active account. The default policy is five failures and a 15 minute temporary lock. Configure it with `AUTH_MAX_FAILED_ATTEMPTS` and `AUTH_LOCK_DURATION_SECONDS`; both must be positive. Expired locks permit another attempt. A failed attempt after expiry starts a new consecutive count; successful completion of authentication deletes the counter row.

Password and MFA verification use the same persisted state. MFA OTP failures increment both the existing per-challenge limit and the account limit. The account's active state and credential state are checked before a password can produce an MFA challenge, and are checked again before an MFA session is issued. API errors remain the generic invalid-credentials response for unknown, inactive, locked, or incorrect credentials.

PostgreSQL upserts make failed count updates atomic across application instances. Only account IDs and event names are audited; passwords, OTPs, tokens, and submitted identity values are excluded. Unknown usernames cannot be attached to an account counter and are not persisted as authentication-attempt records.

This does not provide distributed IP rate limiting. Per-IP or network-level abuse protection requires a shared gateway or rate-limit store (for example, a centrally configured API gateway backed by Redis); an in-process limiter would not coordinate replicas and is intentionally not represented as distributed protection. Reverse proxies must also be configured to supply trusted client address metadata before using IP policy.

The new `V6__account_authentication_protection.sql` migration adds a per-user counter table with a foreign key and cascade cleanup. Rollback consists of deploying the prior application version and dropping this new table only after confirming the prior version does not require the new schema; no prior migration is changed.
