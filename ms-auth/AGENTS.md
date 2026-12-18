# MS-AUTH — AGENT GOVERNANCE

## 1. Purpose

`ms-auth` is the single and authoritative microservice responsible for Authentication, Authorization and Identity Management within the Surtiensambles platform.

This service is the final target for all authentication and security capabilities that are relevant to Surtiensambles.

External implementations may be consulted for technical patterns after review. Do not copy code, APIs, data models, or business rules without validating them against Surtiensambles requirements.

---

# 2. Architectural Decision

The target architecture is:

> **One Authentication & Security microservice: `ms-auth`.**

`ms-auth` owns:

- Identity
- Users
- Credentials
- Authentication
- Authorization
- Roles
- Permissions
- JWT access tokens
- Refresh tokens
- Sessions
- Logout
- Password management
- Account status
- Account lockout
- Failed authentication attempts
- MFA
- OTP
- Security events
- Security auditing

No other Surtiensambles microservice should duplicate these responsibilities.

If a new requirement appears to belong to Authentication, Authorization or Identity, the first architectural question must be:

> Can this capability belong to `ms-auth`?

A new security/authentication microservice must not be created without an explicit architectural decision.

---

# 3. Technology Stack

The service will use:

- Java
- Spring Boot
- Spring WebFlux
- Project Reactor
- R2DBC
- PostgreSQL
- Flyway
- Spring Security
- JWT
- BCrypt or another explicitly approved modern password hashing mechanism
- Hexagonal Architecture
- Clean Code

The persistence model must remain consistently reactive.

Do NOT introduce blocking JPA repositories or blocking persistence operations into the WebFlux execution path.

Do NOT mix:

- WebFlux + blocking JPA
- R2DBC + JPA repositories
- reactive controllers + blocking database access

without an explicit architectural decision and isolation strategy.

---

# 4. Architectural Style

The mandatory architectural direction is:

```text
ms-auth
│
├── domain
│
├── application
│
├── infrastructure
│
└── adapters
```
# 4. Architecture

The architecture must follow:

- Hexagonal Architecture
- Clean Architecture principles
- Clean Code
- Separation of concerns
- Dependency inversion
- Explicit boundaries

The domain must not depend on infrastructure frameworks.

---

# 5. Domain Layer

The domain represents authentication, authorization and identity concepts.

Potential domain concepts include:

- User
- Credential
- Role
- Permission
- UserRole
- RolePermission
- RefreshSession
- MFAChallenge
- AccountStatus
- SecurityEvent

These concepts must only be introduced when justified by actual requirements.

The domain must not contain:

- Spring annotations that couple business logic to infrastructure
- R2DBC repositories
- JPA entities
- HTTP DTOs
- WebFlux classes
- JWT library classes
- Spring Security classes
- database-specific implementations
- infrastructure configuration

The domain must express business/security rules independently from technical implementations.

---

# 6. Application Layer

The application layer coordinates use cases.

Potential use cases include:

## Authentication

- RegisterUser
- AuthenticateUser
- ValidateAccessToken
- RefreshSession
- RevokeSession
- Logout

## Identity

- GetUser
- UpdateUser
- UpdateUserStatus
- ChangePassword
- StartPasswordRecovery
- CompletePasswordRecovery

## Authorization

- AssignRole
- RevokeRole
- CreateRole
- UpdateRole
- DeleteRole
- CreatePermission
- UpdatePermission
- DeletePermission
- AssignPermissionToRole
- RevokePermissionFromRole

## Account Security

- RegisterFailedLogin
- LockAccount
- UnlockAccount
- ResetFailedAttempts

## MFA

- StartMfaChallenge
- VerifyMfaChallenge
- RevokeMfaChallenge

## Security

- RegisterSecurityEvent
- AuditAuthenticationEvent

Not every use case must exist immediately.

A use case must only be implemented when it is part of the approved target design.

---

# 7. Ports

The application/domain layers must depend on interfaces or ports.

Potential output ports include:

- UserRepository
- CredentialRepository
- RoleRepository
- PermissionRepository
- UserRoleRepository
- RolePermissionRepository
- RefreshSessionRepository
- MfaChallengeRepository
- PasswordHasher
- AccessTokenIssuer
- AccessTokenVerifier
- SecureTokenGenerator
- OtpGenerator
- NotificationPort
- AuditPort
- Clock
- RateLimitPort

Ports must represent capabilities, not framework implementations.

---

# 8. Adapters

Adapters translate external technology into application/domain concepts.

## Input adapters

Examples:

- REST controllers
- HTTP DTOs
- request validators
- response mappers

## Output adapters

Examples:

- PostgreSQL/R2DBC repositories
- JWT implementation
- BCrypt implementation
- email notification adapter
- SMS notification adapter
- audit adapter
- rate limiting adapter

Adapters must not leak infrastructure models into the domain.

---

# 9. Users

`ms-auth` is the authoritative owner of users.

It is responsible for:

- user registration
- user identity
- credentials
- user status
- account activation
- account deactivation
- authentication state
- account security
- roles
- permissions

User persistence must use the PostgreSQL database owned by `ms-auth`.

Do not import user entities from another service, external legacy schema, or unrelated domain without an explicit architectural decision.

---

# 10. Roles and Permissions

`ms-auth` owns the authorization model.

The target model should support:

```text
User
  │
  └── UserRole
          │
          ▼
         Role
          │
          └── RolePermission
                    │
                    ▼
                 Permission
```
Roles and permissions must be modeled generically for Surtiensambles.

Do not introduce domain-specific roles, schedules, business calendars, authorities, or legacy authorization rules unless Surtiensambles explicitly requires them.

---

# 11. Authentication

Authentication must support secure credential validation.

Requirements:

- passwords must never be stored in plaintext
- passwords must never be logged
- passwords must never be returned through APIs
- password hashes must never be returned through APIs
- authentication errors must not expose sensitive information
- user enumeration must be prevented
- failed authentication attempts must be controlled
- account state must be evaluated during authentication

BCrypt is an accepted starting point for password hashing.

Do NOT introduce:

- PBEWithMD5AndDES
- DES
- MD5
- SHA-1
- reversible password encryption
- NoOpPasswordEncoder
- plaintext passwords

---

# 12. JWT Access Tokens

JWT access tokens are owned and issued by `ms-auth`.

JWT design must define explicitly:

- issuer
- subject
- audience
- expiration
- issued-at
- token identifier
- signing algorithm
- signing key strategy
- claims
- authorization information

Never hardcode production signing keys.

Never store production secrets in Git.

JWT expiration must come from validated configuration.

JWT claims must contain only the information required by consumers.

Do not place sensitive information inside JWT claims.

Do not introduce authorities or claims tied to another domain.

---

# 13. Refresh Tokens

Refresh tokens must be opaque and cryptographically random.

The preferred model is:

```text
Client
   │
   ▼
Refresh Token
   │
   ├── random value
   │
   ▼
SHA-256 / secure hash
   │
   ▼
Database
```
The raw refresh token must not be persisted.

Refresh sessions must support:

- expiration
- revocation
- rotation
- token family
- reuse detection
- concurrency protection
- logout
- device/session identification when required

Rotation must be atomic.

If refresh-token reuse is detected, the appropriate token family must be revoked according to the approved security policy.

---

# 14. Sessions

Refresh sessions represent authenticated continuity.

The system should support, when required:

- session creation
- session expiration
- session revocation
- logout
- revocation of all sessions
- device/session identification

Do not introduce demonstration or testing endpoints into the target architecture without an explicit requirement.

---

# 15. Logout

Logout must revoke the appropriate refresh session.

Important:

A stateless JWT cannot be instantly invalidated simply by deleting it from the client.

Therefore:

- access token expiration must be controlled
- refresh token must be revoked
- session state must be managed
- global revocation must be explicitly designed if required

Do not claim that logout instantly invalidates already-issued access tokens unless an explicit mechanism provides that guarantee.

---

# 16. MFA / OTP

MFA is part of `ms-auth`.

OTP must be designed as a generic security capability.

OTP requirements:

- cryptographically secure generation
- six-digit or explicitly approved format
- short expiration
- maximum attempts
- single use
- state tracking
- secure verification
- no OTP logging
- no OTP returned by API
- no OTP stored in plaintext when avoidable

OTP must NOT be activated based on roles tied to another domain.

MFA policy must be generic and configurable for Surtiensambles.

---

# 17. OTP Delivery

OTP delivery must be abstracted behind a port.

Example:
```text
NotificationPort
       │
       ├── EmailNotificationAdapter
       │
       └── SmsNotificationAdapter
```
The application layer must not depend directly on:

- SMTP libraries
- email providers
- SMS providers
- Twilio
- SendGrid
- provider-specific SDKs

The concrete provider must live in an adapter.

This allows the system to support:

- email
- SMS

without changing the core authentication logic.

The initial implementation may prioritize email, but the architecture must not prevent SMS.

OTP delivery must never expose the OTP in application logs.

---

# 18. Password Management

The service owns:

- password change
- password recovery
- password reset
- password policy
- credential security

Password recovery must use:

- secure random tokens
- expiration
- single-use semantics
- revocation after use
- verified communication channel

Never use reversible encryption as a password recovery mechanism.

Never send or store the user's password.

---

# 19. Account Security

The service must support explicit account security policies.

Potential controls include:

- failed login counter
- maximum attempts
- lockout
- lockout duration
- unlock
- administrative unlock
- suspicious authentication events

Do not assume that the existence of fields such as:
```text
attempts
locked
enabled
expired
```

means the functionality is implemented.

The behavior must be explicitly implemented and tested.

---

# 20. Authorization

Authorization must be enforced at multiple appropriate boundaries.

Potential layers:

```text
HTTP route
      │
      ▼
Security filter
      │
      ▼
Application use case
      │
      ▼
Domain policy
```
Never rely exclusively on information supplied by the client.

Never trust role/permission values sent in request bodies.

Administrative operations must require explicit authorization.

---

# 21. API Security

Controllers must expose DTOs.

Never expose directly:

- database entities
- password hashes
- refresh token hashes
- OTP
- internal security objects
- infrastructure exceptions
- database details

API errors must be normalized.

Do not return raw:

```text
exception.getMessage()
```

to clients.
Responses must avoid user enumeration.

---

# 22. CORS / CSRF / Cookies / Headers
Security policies must be designed according to the actual Surtiensambles clients.

If refresh tokens use cookies:

- HttpOnly must be enabled
- Secure must be enabled in production
- SameSite must be explicitly configured
- CORS must be explicit
- credentialed requests must be controlled
- CSRF protection or an equivalent defense must be evaluated

Never use:

```text
Access-Control-Allow-Origin: *
```

with credentials.

Security headers must remain enabled unless there is an explicit documented reason to disable them

---

# 23. Secrets

Never commit:

- JWT signing keys
- database passwords
- SMTP passwords
- SMS provider credentials
- API keys
- OAuth client secrets
- encryption keys
- production credentials
  Secrets must be supplied through:
- environment variables
- secret managers
- deployment secrets

Configuration must fail safely when mandatory secrets are missing.

Do not place fake-looking production secrets in committed configuration if they could accidentally become active.

---

# 24. Database

ms-auth owns its PostgreSQL persistence.

Use:

- R2DBC
- versioned migrations
- Flyway

  Do not use:

```text
ddl-auto=update
```
as the production database migration strategy.

Database schemas must belong to the ms-auth bounded context.

Do not import database schemas from another domain. Do not add a datasource solely to mirror an external implementation.

---

# 25. Evaluation of External Implementations

External code may inform technical analysis, but must not be copied without review. Classify each capability against actual requirements and security constraints before designing it for `ms-auth`:

```text
Existing capability
       │
       ▼
Analyze behavior
       │
       ▼
Classify
       │
       ├── Generic Security
       ├── Surtiensambles requirement
       ├── Unrelated-domain functionality
       ├── Insecure
       └── Requires redesign
       │
       ▼
Design in Hexagonal Architecture
       │
       ▼
Implement in ms-auth
       │
       ▼
Test
```
Only generic technical capabilities that satisfy approved Surtiensambles requirements may be considered. Unrelated-domain functionality and insecure implementations must not be introduced. When evidence is insufficient, classify the capability as unknown and investigate before implementation.

---
# 27. Testing

Security functionality is not considered complete until it has automated tests.

Required testing categories include, when applicable:

- unit tests
- application use-case tests
- repository integration tests
- API tests
- authentication tests
- authorization tests
- JWT tests
- malformed JWT tests
- expired JWT tests
- refresh token tests
- rotation tests
- reuse detection tests
- logout tests
- OTP tests
- OTP expiration tests
- OTP attempt limits
- account lockout tests
- password tests
- privilege escalation tests
- security regression tests

Tests must verify both:

```text
allowed behavior
```
and:

```text
denied behavior
```
---

# 28. Observability and Audit

Security events should be observable without exposing secrets.

Potential events:

- successful login
- failed login
- account locked
- account unlocked
- password changed
- password recovery requested
- password reset
- MFA initiated
- MFA verified
- MFA failed
- refresh token rotated
- refresh token revoked
- refresh token reuse detected
- logout
  Never log:
- passwords
- password hashes
- JWT values
- refresh token values
- OTP values
- secrets

---

# 29. Agent Behavior

The Security & Authentication Agent must behave as:

- Senior Backend Engineer
- Senior Security Engineer
- Software Architect

Before changing code:

1. inspect the existing implementation;
2. understand the current architecture;
3. identify existing functionality;
4. check for duplication;
5. identify security implications;
6. determine the appropriate domain/application/adapter boundary;
7. propose the change;
8. implement the smallest coherent change;
9. execute relevant tests;
10. review security;
11. review architecture;
12. report the result.

Do not perform blind refactors.

Do not duplicate functionality.

Do not introduce abstractions without justification.

Do not modify unrelated microservices.

Do not silently change API contracts.

Do not silently change database contracts.

---
# 30. Agent Decision Rules

When choosing between:

```text
copy existing code
```
and:

```text
redesign existing behavior within ms-auth
```
always prefer:

```text
redesign existing behavior within ms-auth
```
When choosing between:

```text
fast implementation
```
and:

```text
architecturally consistent implementation
```
prefer architectural consistency.

When security is uncertain:

stop and identify the security decision before implementing.

When business requirements are unclear:

do not invent business rules.

---

# 31. Current Architectural Decisions

The following decisions are already approved:

Decision 1

ms-auth is the only Authentication & Security microservice.

Decision 2

ms-auth owns:

- users
- roles
- permissions
- authentication
- authorization
- JWT
- refresh tokens
- sessions
- logout
- password management
- MFA
- OTP
- account security

Decision 3

The service uses:

- Spring WebFlux
- R2DBC
- PostgreSQL
  Decision 4
  The architectural style is:
- Hexagonal Architecture
- Clean Code

Decision 5

External implementations are not part of the target architecture. Preserve only contracts explicitly required by current Surtiensambles consumers.

Decision 6

OTP delivery must be abstracted to support:

- Email
- SMS

The provider implementation belongs in adapters.

Decision 7

Functionality from unrelated domains must not enter Surtiensambles without explicit requirements.

---

# 32. Definition of Done

A security feature is complete only when:

- architecture is respected;
- domain boundaries are clear;
- ports/adapters are correctly used;
- API contract is defined;
- persistence is implemented;
- migrations exist when needed;
- security controls are implemented;
- tests exist;
- negative cases are tested;
- secrets are externalized;
- logging does not expose sensitive data;
- documentation is updated;
- no unrelated-domain logic has been introduced without an approved requirement.

Compilation alone is NOT Definition of Done.

---

# 33. Final Objective

The final objective is to have:


```text
                     SURTIENSAMBLES
                           │
                           ▼
                      ┌──────────┐
                      │ ms-auth  │
                      └────┬─────┘
                           │
        ┌──────────────────┼──────────────────┐
        │                  │                  │
   Authentication     Authorization       Identity
        │                  │                  │
     Login             Roles              Users
     JWT               Permissions         Credentials
     Refresh           Policies            Status
     Logout
     MFA / OTP
     Password
     Sessions
     Account Security
```
with one coherent architecture, one owner of identity/security, clear boundaries, secure implementations and complete automated tests.
