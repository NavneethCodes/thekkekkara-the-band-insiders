# Thekkekkara Insiders

A multi-band gig management and scheduling platform being built by **Thekkekkara Productions**. It brings together a private management application for band owners, managers and performers, and a public-facing band website for audiences and prospective clients.

Thekkekkara is the initial band on the platform. The architecture supports multiple bands, independent memberships and band-specific roles.

> **Development status:** Identity V1 is actively being developed. Infrastructure and the remaining service/client scaffolds are in place. The platform is not yet production-ready.

## Product scope

### Private Insiders application

- Manage bands, members, roles and permissions.
- Create, schedule and cancel gigs; assign performers and track invitations.
- Maintain setlists, song order, BPM, key and musician assignments.
- Track performer wages, event revenue, expenses and manual payment status.
- Deliver gig updates and notifications through web and mobile clients.

### Public band website (planned)

- Present the band's profile, published member profiles, photos and videos.
- Enable visitors to submit booking and rate enquiries.
- Allow authorized owners and managers to manage their own band's published content and enquiries.
- Keep private rosters, financial information and internal scheduling data separate from public content.

## Technology stack

| Layer | Technology |
| --- | --- |
| Backend | Java 25 (Identity), Java 21 (other service scaffolds), Spring Boot 4.1.0, Maven |
| Persistence | PostgreSQL 18.4, Spring JDBC, NamedParameterJdbcTemplate, manual row mapping, Flyway |
| Authentication | Spring Security, OAuth2 Resource Server, RSA-signed JWTs, BCrypt |
| Gateway (planned) | Spring Cloud Gateway Server WebMVC |
| Cache / infrastructure | Redis 8, Docker, Docker Compose |
| Web | Angular 21, TypeScript, SCSS |
| Mobile | Flutter, Dart (SDK constraint `^3.12.2`) |

The backend uses explicit SQL and JDBC rather than JPA or Hibernate. Each stateful microservice owns its PostgreSQL schema and database role. Redis is available for caching and other service requirements; application caching is not yet fully implemented.

## Architecture

```mermaid
flowchart TD
    Private["Private Angular / Flutter clients"] --> Gateway["API Gateway - planned"]
    Public["Public band website - planned"] --> Gateway
    Gateway --> Identity["Identity"]
    Gateway --> Operations["Gig / Assignment / Calendar / Setlist"]
    Gateway --> Support["Finance / Media / Notification"]
    Identity --> DB[("PostgreSQL - service-specific schemas")]
    Operations --> DB
    Support --> DB
    Gateway -. planned .-> Redis[("Redis")]
```

This diagram represents the target architecture, not the currently deployed system. Gateway will handle routing, incoming JWT checks, CORS and rate limiting; individual services will enforce their own resource-level permissions. Identity is the authority for user accounts, platform administration, band ownership and membership.

### Microservices

| Service | Responsibility | Current status |
| --- | --- | --- |
| `identity-service` | Authentication, users, bands, roles and memberships | In development |
| `gateway-service` | API routing and incoming request controls | Scaffolded |
| `gig-service` | Gig creation, details, scheduling and cancellation | Scaffolded |
| `assignment-service` | Performer assignments and invitation state | Scaffolded |
| `calendar-service` | Role-aware scheduling views | Scaffolded |
| `setlist-service` | Songs, setlists and performance assignments | Scaffolded |
| `finance-service` | Performer wages, revenue and expenses | Scaffolded |
| `media-service` | Photo/video asset metadata and storage | Scaffolded |
| `notification-service` | Notifications and delivery history | Scaffolded |

Public-site publishing and booking enquiry contracts are planned; final service ownership will be determined during feature design.

## Repository structure

```text
thekkekkara-the-band-insiders/
|-- services/
|   |-- identity-service/
|   |-- gateway-service/
|   |-- gig-service/
|   |-- assignment-service/
|   |-- calendar-service/
|   |-- setlist-service/
|   |-- finance-service/
|   |-- media-service/
|   `-- notification-service/
|-- frontend/
|   |-- web/             Angular application
|   `-- mobile/          Flutter application
|-- infrastructure/
|   `-- docker/          PostgreSQL, Redis and database initialization
|-- README.md
`-- LICENSE
```

Each service is a separate Maven project with its own configuration, dependencies and entry point.

## Security and access control

Identity uses a stateless OAuth2 resource server with RSA-signed access tokens. Passwords are hashed using BCrypt. Authorization resolves the authenticated user from Spring Security rather than accepting caller-supplied requester IDs.

Platform administrators are independent of band memberships. Within a band, the fixed administrative hierarchy is `OWNER > MANAGER > MEMBER/custom performer roles`. Users can hold multiple roles in multiple bands; permissions are evaluated against the relevant band and highest applicable privilege.

| Operation | Platform admin | Owner | Manager | Member |
| --- | --- | --- | --- | --- |
| Create users and bands | Yes | No | No | No |
| Update band details | Yes | Yes | Yes | No |
| View members of an authorized band | Yes | Yes | Yes | Yes |
| Manage ordinary memberships | Yes | Yes | Yes | No |
| Manage manager assignments | Yes | Yes | No | No |
| Create/delete custom role definitions | Yes | Yes | No | No |
| Assign ownership | Yes | No | No | No |
| Directly remove ownership | No | No | No | No |

Band-level membership changes require authority over both the affected role and the target user's privilege level. Reserved system roles are protected; custom performer roles carry ordinary privileges. Account status and platform administrator privileges are checked against the database. Role and membership mutations use transactional band-row locking.

These protections are implemented, but PostgreSQL and API integration verification remain pending.

Never commit real `.env` files, RSA private keys, production credentials, tokens or other secrets. Do not expose internal service ports directly to the public internet. Fresh production databases use a dedicated, interactive operator-only administrator bootstrap command (see the migration guide); it remains subject to PostgreSQL integration verification before deployment.

## Local development

### Prerequisites

- JDK 25 (required for Identity; also builds the Java 21 service targets).
- Maven or the service-local Maven wrapper.
- Docker Desktop / Docker Engine with Docker Compose.
- Node.js and npm compatible with Angular 21.
- Flutter SDK compatible with `frontend/mobile/pubspec.yaml`, Android SDK or another supported mobile target.

### 1. Start PostgreSQL and Redis

From the repository root:

```powershell
cd infrastructure/docker
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
```

Fill in your local database name, administrator credentials, per-service schema names and database credentials, and local ports. Start the infrastructure:

```powershell
docker compose up -d
docker compose ps
```

The Compose configuration uses persistent volumes and an initialization script to provision service schemas and database roles. The initialization script runs when a new PostgreSQL data volume is created; changing environment values does not automatically rewrite an existing database.

### 2. Start Identity Service

From the repository root:

```powershell
cd services/identity-service
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
```

Configure the following environment variables with your own local values:

| Variable | Purpose |
| --- | --- |
| `IDENTITY_DB_HOST`, `IDENTITY_DB_PORT` | PostgreSQL host and port |
| `IDENTITY_DB_NAME` | Database name |
| `IDENTITY_DB_SCHEMA` | Identity schema (`auth` for the current migration chain) |
| `IDENTITY_DB_USER`, `IDENTITY_DB_PASSWORD` | Identity database credentials |
| `SERVER_PORT` | Identity HTTP port |
| `JWT_PRIVATE_KEY_PATH`, `JWT_PUBLIC_KEY_PATH` | Paths to the local RSA signing keys |
| `JWT_ISSUER` | Configured JWT issuer |
| `JWT_AUDIENCE` | Expected API audience (defaults to `thekkekkara-insiders-api`) |

The RSA private key must be in PKCS#8 PEM format and the public key in X.509 PEM format; matching RSA keys of at least 2048 bits are required. Keep keys outside version control. JWT issuer, audience and key paths are configured in the example file; replace placeholders with local values.

Load a trusted local `.env` file into the PowerShell process:

```powershell
Get-Content .env | Where-Object { $_ -match '^\w+=' } | ForEach-Object {
    $name, $value = $_ -split '=', 2
    Set-Item -Path "env:\$name" -Value $value
}
```

Start Identity with the **development** Spring profile when using the local development database:

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

The service is available at `http://localhost:<SERVER_PORT>`. Check `/actuator/health` to verify startup. If using an IDE, configure the same environment variables and active profile in the run configuration.

On Linux or macOS, load the local environment with `set -a; source ./.env; set +a`, then run `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`.

#### Flyway migration profiles

- Default and `prod` profiles load only V1-V4 and V9-V14 from `src/main/resources/db/migrations`.
- The explicit `dev` profile loads the additional V5–V8 fixtures from `src/dev/db/migrations`.
- The dev migration contents remain unchanged and reside outside packaged application resources.
- Never reset a database or repair Flyway history simply to switch profiles; use a separate fresh production database.

See the [Identity Service migration guide](services/identity-service/README.md) for profile behavior, migration history precautions and verification steps.

### 3. Start the Angular web scaffold

From the repository root:

```powershell
cd frontend/web
npm ci
npm start
```

The development server normally runs at `http://localhost:4200`. Feature implementation and backend integration remain planned.

### 4. Start the Flutter mobile scaffold

From the repository root:

```powershell
cd frontend/mobile
flutter doctor
flutter pub get
flutter run
```

Use a configured emulator or supported physical device. This is currently the client scaffold, not a completed Insiders mobile app.

## Testing and release readiness

From `services/identity-service`, run the complete current test suite:

```powershell
mvn clean test
```

Latest verified result: **51 tests passed** (authorization, migration profiles, bootstrap, JWT, error contract, update services and application context). Compilation, clean resource isolation and isolated context startup passed. Role/user updates, account status, password change, session revocation, standardized errors, database constraints and transactional audit events are implemented. Real PostgreSQL migration/concurrency, bootstrap verification, Bruno runtime checks, dependency review and final JAR packaging inspection remain outstanding. See the [Identity release checklist](services/identity-service/RELEASE-CHECKLIST.md) and [Bruno collection](tests/bruno/identity-v1/README.md).

### Development roadmap

1. Complete Identity V1 integration review: verify PostgreSQL migrations, bootstrap, role/user/account updates, session revocation, audit and error behavior, Bruno tests and clean packaging.
2. Implement Gateway only after the Identity release gate is met.
3. Implement Gig, Assignment and Calendar, followed by Setlist, Finance, Media and Notification as service contracts mature.
4. Implement private web/mobile workflows and the public website, including manager publishing and booking enquiries.
5. Complete integration, deployment, observability, reliability and performance validation.

The API response-time target is below 2.5 seconds; this is a design objective, not a measured guarantee. Managed deployment and low-cost cloud infrastructure remain future planning work.

## License

Copyright (c) 2026 Thekkekkara Productions. All rights reserved.

This is proprietary software. Commercial distribution, modification, reproduction or reverse-engineering is prohibited without prior written consent. Refer to [LICENSE](LICENSE) for the full terms.
