# RBAC in `ms-auth`

`ms-auth` is the single owner of roles, permissions, and their assignments. The existing `Usuario` model and `Long` identity id are preserved. `Rol` and `Permiso` use normalized uppercase codes as stable identifiers; update operations cannot change those codes. Deactivation keeps role and permission rows and does not cascade-delete their relationships.

Business persistence uses Spring Data R2DBC. `V2__create_rbac_schema.sql` creates or extends the RBAC schema, preserves existing role rows, and derives codes for legacy roles that do not yet have one. It does not seed a default role, permission catalog, or administrator. Unique constraints and foreign keys protect relationships under concurrent requests.

Application use cases reject assignments to missing or deleted users and inactive roles/permissions. Effective permission calculation traverses user-role and role-permission links and omits inactive roles and permissions. Deleted identities receive an empty effective permission set.

## Routes and required permissions

Every non-public route requires a verified JWT. Permission codes map directly to Spring authorities without prefixing or rewriting:

| Operations | Required permission |
|---|---|
| Read roles | `ROLE_READ` |
| Create, update, deactivate roles | `ROLE_MANAGE` |
| Read permissions and role-permission links | `PERMISSION_READ` |
| Create, update, deactivate permissions or edit role-permission links | `PERMISSION_MANAGE` |
| Read another user's roles or effective permissions | `USER_READ` |
| Assign or revoke a user's role | `USER_ROLE_MANAGE` |

`/api/users/me` and `/api/auth/profile` use the validated JWT subject as the current user's id. A request path, body, query parameter, or arbitrary header is not accepted as proof of identity.

Role and permission `DELETE` operations are logical deactivations. HTTP responses use DTOs rather than persistence entities. Business errors preserve the `correlationId` response convention.

## First administrator provisioning

There is no bootstrap endpoint or automatic administrator. Provision the first administrator through a controlled operational procedure: verify the identity, require approval from two responsible operators, and have a DBA apply a transactional, audited change that creates the required permission codes and links them to a role and the verified identity. Validate the resulting assignment through a separate authorized review. Never place credentials or signing keys in the repository.

## Validation limits

RBAC unit tests cover code normalization, duplicate creation, assignment eligibility, inactive roles/permissions, and effective permission deduplication. PostgreSQL and Flyway were not run against a live database in this phase; migration SQL was reviewed statically. The Foundation Implementation and Users / Identity Foundation reports referenced by the prior prompt were absent from the repository, so the actual code was treated as authoritative.
