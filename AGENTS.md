# Surtiensambles - Codex Instructions

## 1. Project Identity

This repository contains the Surtiensambles platform.

The project is organized as a set of microservices and frontend applications.

The primary development environment is:

- Windows 11
- IntelliJ IDEA
- Codex CLI
- Git

Infrastructure and deployment are managed through:

- WSL 2
- Ubuntu
- Docker
- Docker Compose
- Kubernetes / Minikube when required

The source code is primarily developed and maintained from Windows.

Infrastructure, containers and deployment activities may be executed through WSL 2.

---

## 2. Critical Domain Rule

Surtiensambles is NOT the Embargos project.

Do not introduce, preserve, or assume business concepts from the Embargos domain.

The following concepts must NOT be introduced into Surtiensambles unless explicitly requested:

- Embargos
- Desembargos
- Reiteraciones
- Traslados
- Clientes especiales
- Any other Embargos-specific business terminology or business rules

The repository may contain:

`ms-security-em`

This microservice was originally developed for another project and domain.

`ms-security-em` is considered a TECHNICAL REFERENCE ONLY.

Its business logic must NOT be assumed to belong to Surtiensambles.

Do not copy business rules from `ms-security-em` into `ms-security`.

Any reusable functionality must first be analyzed and explicitly adapted to the Surtiensambles domain.

---

## 3. Project Architecture

Surtiensambles is organized as a collection of independent microservices and frontend applications.

Each microservice should be treated as an independent bounded context.

Current repository components include, but are not necessarily limited to:

- `ms-security`
- `ms-security-em`
- `ms-auth`
- `ms-cliente`
- `ms-common`
- `ms-inventario`
- `ms-producto`
- `ms-usuario`
- `inventario-frontend`
- `usuarios`
- `laboratorio-ibm-mq`

Do not assume that all existing components are production-ready.

The actual implementation must always be inspected before making architectural or functional decisions.

---

## 4. Agent-Oriented Development Strategy

The long-term objective of Surtiensambles is to evolve toward an agent-oriented architecture.

Each microservice should eventually have a specialized development agent capable of:

- Understanding the microservice
- Understanding its business domain
- Understanding its architecture
- Understanding its APIs
- Understanding its database
- Understanding its dependencies
- Implementing functionality
- Maintaining existing functionality
- Creating and maintaining tests
- Detecting technical problems
- Proposing improvements

The agent responsible for one microservice must not modify unrelated microservices unless explicitly authorized.

Current priority:

1. Analyze `ms-security`
2. Analyze `ms-security-em`
3. Identify reusable technical capabilities
4. Remove or avoid domain-specific assumptions from Embargos
5. Define the functional requirements of `ms-security`
6. Define the technical architecture of `ms-security`
7. Implement the required functionality
8. Create and execute automated tests
9. Document the resulting architecture
10. Establish the specialized agent context for `ms-security`

---

## 5. Current Development Focus

The current development focus is:

`ms-security`

The main reference implementation is:

`ms-security-em`

Important:

`ms-security-em` must be analyzed as a reference implementation only.

Do not automatically copy its code, entities, business rules, APIs, database structures or workflows.

The objective is to determine which technical capabilities are useful for Surtiensambles and which concepts must be discarded because they belong to the Embargos domain.

---

## 6. General Agent Rules

Before modifying code, the agent MUST:

1. Inspect the existing implementation.
2. Inspect the relevant project structure.
3. Inspect dependencies.
4. Inspect configuration files.
5. Inspect database-related code.
6. Inspect existing APIs.
7. Inspect existing tests.
8. Identify integrations with external systems.
9. Identify existing business rules.
10. Identify possible impacts on other components.

The agent must not make assumptions when the repository does not provide sufficient information.

When information is missing, explicitly state the missing information.

---

## 7. Planning Before Implementation

For simple changes, the agent may implement the change directly when the scope is clear.

For significant changes, the agent MUST first create and explain an implementation plan.

Significant changes include:

- Authentication changes
- Authorization changes
- JWT changes
- Database migrations
- New microservice integrations
- New APIs
- Major refactoring
- Changes to security architecture
- Changes affecting multiple microservices
- Changes to Docker or deployment architecture
- Changes to shared libraries
- Changes to contracts between services

The implementation plan should include:

1. Current state
2. Problem
3. Proposed solution
4. Files/components affected
5. Dependencies
6. Risks
7. Tests required
8. Rollback considerations when applicable

Do not implement a major architectural change before the plan is understood.

---

## 8. Scope Control

When the user requests work on a specific microservice, limit changes to:

- That microservice
- Its tests
- Its explicitly required configuration
- Its explicitly required dependencies

Do not modify unrelated microservices.

Do not perform unrelated refactoring.

Do not reorganize the entire repository unless explicitly requested.

Do not change public contracts of other microservices without authorization.

---

## 9. Security Rules

Security-related functionality is considered critical.

This includes:

- Authentication
- Authorization
- JWT
- Passwords
- Credentials
- Access tokens
- Refresh tokens
- Sessions
- Roles
- Permissions
- MFA
- OTP
- Encryption
- Hashing
- Secrets
- Security filters
- Security configuration

Security changes MUST be implemented carefully and validated with automated tests.

Never:

- Hardcode passwords
- Hardcode credentials
- Hardcode tokens
- Hardcode private keys
- Commit secrets
- Expose secrets in logs
- Store plaintext passwords
- Store sensitive credentials in source code

Use configuration/environment variables for secrets.

Never commit `.env` files containing real credentials unless explicitly required and known to be safe.

---

## 10. Database Rules

Before changing database-related functionality:

1. Inspect the existing schema.
2. Inspect entities.
3. Inspect repositories.
4. Inspect migrations if they exist.
5. Inspect database configuration.
6. Identify relationships.
7. Identify existing constraints.
8. Identify potential compatibility issues.

Do not delete or modify existing data structures without explicit authorization.

Prefer backward-compatible changes when possible.

Database changes must include appropriate tests or validation.

---

## 11. API Rules

Before creating or modifying an API:

1. Inspect existing endpoints.
2. Inspect DTOs.
3. Inspect validation rules.
4. Inspect error handling.
5. Inspect authentication and authorization requirements.
6. Inspect existing consumers when available.

API contracts must be explicit.

Do not break existing API contracts without authorization.

When introducing a breaking change, document:

- Previous contract
- New contract
- Reason
- Migration strategy

---

## 12. Error Handling

The agent should preserve consistent error handling across the microservice.

Errors should:

- Be meaningful
- Avoid exposing sensitive information
- Use appropriate HTTP status codes
- Follow existing project conventions
- Be testable

Do not expose:

- Passwords
- Tokens
- Credentials
- Stack traces to clients
- Internal secrets
- Sensitive database information

---

## 13. Logging

Logs should provide enough information to diagnose problems without exposing sensitive information.

Never log:

- Passwords
- Access tokens
- Refresh tokens
- OTP values
- Secrets
- Private keys
- Sensitive credentials

Use appropriate log levels.

---

## 14. Testing Rules

Every significant implementation change should include appropriate tests.

Prefer:

- Unit tests
- Integration tests
- API tests
- Security tests
- Repository tests
- Contract tests when applicable

Before considering a change complete:

1. Run the relevant tests.
2. Run the build.
3. Review failures.
4. Fix relevant failures.
5. Review the final diff.

Do not claim that a feature works without validating it when validation is possible.

---
## 15. Git Rules

Before modifying code:

``` bash
git status
```

The agent must understand:

-   Current branch
-   Modified files
-   Untracked files
-   Existing user changes

Never discard user changes without explicit authorization.

Never execute destructive commands such as:

``` bash
git reset --hard
git clean -fd
git checkout -- .
```

unless explicitly authorized.

After modifications:

1.  Run tests.
2.  Run the build.
3.  Review the diff.
4.  Run `git status`.
5.  Clearly summarize the changes.

Do not create commits unless explicitly requested by the user.

------------------------------------------------------------------------

## 16. Documentation Rules

Important architectural, technical and business decisions must be
documented under:

`/docs`

Documentation should explain:

-   What was decided
-   Why it was decided
-   What problem it solves
-   Alternatives considered
-   Dependencies
-   Constraints
-   Risks
-   Expected behavior

Documentation must remain consistent with the actual implementation.

Do not create documentation that describes functionality that does not
exist.

------------------------------------------------------------------------

## 17. Microservice Agent Documentation

Each microservice may eventually contain its own:

`AGENTS.md`

A microservice-specific `AGENTS.md` should contain information such as:

-   Microservice responsibility
-   Business domain
-   Architecture
-   Important packages
-   APIs
-   Database
-   Security requirements
-   External integrations
-   Testing strategy
-   Development rules
-   Known limitations

A microservice-specific `AGENTS.md` must not contradict the root
`AGENTS.md`.

The most specific applicable instructions should be followed when
working inside that microservice.

------------------------------------------------------------------------

## 18. Reference Implementations

Existing microservices may be used as technical references.

However, the agent must distinguish between:

### Technical functionality

Examples:

-   JWT implementation
-   Spring Security configuration
-   Exception handling
-   Docker configuration
-   Database access patterns
-   REST patterns
-   Testing patterns
-   Logging patterns

and:

### Business functionality

Examples:

-   Business entities
-   Business workflows
-   Domain-specific validations
-   Business terminology
-   Domain-specific permissions
-   Domain-specific processes

Technical functionality may be reusable after analysis.

Business functionality must be explicitly validated before being
introduced into another microservice.

------------------------------------------------------------------------

## 19. Embargos Isolation Rule

`ms-security-em` originated from the Embargos project.

Therefore:

**DO NOT transfer Embargos business logic into Surtiensambles.**

If code from `ms-security-em` contains terms, entities, services,
repositories, validations or workflows related to Embargos, identify
them and classify them as:

`EMBARGOS-SPECIFIC`

Do not migrate them automatically.

Reusable functionality should be classified as:

`GENERIC-SECURITY`

Examples:

-   Authentication
-   Password hashing
-   JWT
-   Refresh tokens
-   Role management
-   Permission management
-   Security filters
-   OTP infrastructure
-   Session management

The classification must be validated before implementation.

------------------------------------------------------------------------

## 20. Agent Behavior

The agent should behave as a senior software engineer working on a
production microservices platform.

The agent should:

-   Prefer simple solutions
-   Avoid unnecessary complexity
-   Preserve existing functionality
-   Follow existing project conventions
-   Explain important decisions
-   Identify risks
-   Validate changes
-   Keep changes focused
-   Avoid speculative implementations

The agent should not blindly follow a request if the requested
implementation would clearly introduce security, architectural or data
integrity problems.

When a requirement is ambiguous, identify the ambiguity before
implementing a significant change.

------------------------------------------------------------------------

## 21. Current Task

The immediate objective is to understand and evolve:

`ms-security`

The reference implementation is:

`ms-security-em`

The first task is analysis.

Before modifying code, determine:

-   What `ms-security` currently does
-   What `ms-security-em` currently does
-   Which security capabilities already exist
-   Which capabilities are missing
-   Which capabilities are reusable
-   Which functionality belongs exclusively to Embargos
-   Which functionality belongs to Surtiensambles
-   What architecture should be used
-   What documentation is required
-   What implementation should be performed first

No implementation should begin until this analysis has been completed
for the current scope.
