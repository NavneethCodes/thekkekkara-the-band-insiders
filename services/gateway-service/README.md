# Gateway V1 — local review implementation

Gateway uses Spring Cloud Gateway Server MVC, Java 25, Spring Boot 4.1.3 and the existing Spring Cloud 2025.1.2 train. It has no relational database. A dedicated Redis instance stores short-lived login rate counters. Docker is started manually; Gateway does not manage container lifecycle. The current implementation is local-only and forwards to the disposable V14 Identity review instance, not actual band data.

## Route contract

| Method | Path | Access | Destination |
| --- | --- | --- | --- |
| GET | `/actuator/health` | Local public health | Gateway |
| POST | `/api/v1/auth/login` | Public login | Identity review |
| POST | `/api/v1/auth/logout-all` | Authenticated | Identity review |
| GET | `/api/v1/users/me`, `/api/v1/users/userId`, `/api/v1/users/username`, `/api/v1/users/useremail` | Authenticated | Identity review |
| POST | `/api/v1/users`, `/api/v1/bands` | Authenticated | Identity review |
| PUT | `/api/v1/users/{userId}`, `/api/v1/users/{userId}/status`, `/api/v1/users/me/password`, `/api/v1/bands/{bandId}` | Authenticated | Identity review |
| DELETE | `/api/v1/users/{userId}`, `/api/v1/bands/{bandId}` | Authenticated | Identity review |
| GET | `/api/v1/bands/bandId`, `/api/v1/bands/bandName` | Authenticated | Identity review |
| GET, POST | `/api/v1/bands/{bandId}/roles` | Authenticated | Identity review |
| GET, PUT, DELETE | `/api/v1/bands/{bandId}/roles/{roleId}` | Authenticated | Identity review |
| GET | `/api/v1/bands/{bandId}/roles/name/{roleName}` | Authenticated | Identity review |
| POST | `/api/v1/bands/{bandId}/memberships` | Authenticated | Identity review |
| GET | `/api/v1/bands/{bandId}/members`, `/api/v1/bands/{bandId}/members/{userId}/roles` | Authenticated | Identity review |
| DELETE | `/api/v1/memberships/{membershipId}`, `/api/v1/bands/{bandId}/members/{userId}` | Authenticated | Identity review |
| Any other route | Any | Denied | None |

All 27 Identity method/path contracts are declared once in `IdentityRoute.java`; both routing and security consume that catalog. Authentication at Gateway is not authorization to perform a business operation. Identity applies its own platform, owner, manager, membership and current session checks to the supplied bearer token.

Gateway validates RS256 tokens using the Identity **public** key, issuer, audience, timestamps, positive subject and authentication-version claim. Identity still makes the authoritative account/session and authorization decisions; Gateway does not treat possession of a token as proof of band membership. Client-provided forwarding/identity metadata is removed, and no replacement identity headers are generated. No private signing key, database account, downstream business routes, or actual band data are required. Keep this service on loopback until end-to-end and deployment checks are complete.

## Operational controls

Login is limited by a Redis-backed atomic fixed-window counter, default 10 attempts per direct peer IP per 60 seconds. The counter stores no user credentials or tokens. Exhausted windows return 429 with Retry-After; unavailable Redis returns 503 without forwarding login. All attempts count, including successful login. Local review users share the loopback peer address; do not use bulk login runners. Passive failure handling is not a production-grade distributed abuse prevention strategy. Production will need a reviewed trusted-proxy and account-level policy.

Browser cross-origin access is denied by default. For local Angular development set `GATEWAY_CORS_ALLOWED_ORIGINS=http://127.0.0.1:4200` (or the exact local origin). No wildcard origins or credentialed CORS are enabled. The Gateway validates the token independently of CORS. HTTP client connection/read limits are 2s/5s, redirects are not followed, and writes are not retried. Transport failures return generic JSON 502/504; legitimate Identity HTTP responses are preserved.

## Build and run

From the repository root, start Docker Desktop, then the existing disposable Identity V14 review database and application (port 18083; do not start the live-data target for Gateway review). In the Gateway directory start the separate review Redis:

```powershell
cd services/gateway-service
docker compose up -d
docker compose ps
mvn clean package
# If missing, copy the template to a private review configuration.
if (-not (Test-Path .env.review)) { Copy-Item gateway-review.env.example .env.review }
.\start-gateway-review.ps1
```

Use the same disposable RSA public key and issuer as the review Identity service, not the persistent live signing keys. Default review URL is fixed and other targets are rejected. Redis is bound to local port 56379 and is deliberately ephemeral. `GET http://127.0.0.1:18080/actuator/health` should report UP when Redis is available. The [Bruno collection](../../tests/bruno/gateway-v1/README.md) verifies health, normal login and profile; use only disposable credentials in a private environment, never Git. Stop Gateway with Ctrl+C and stop the dedicated review Redis with `docker compose stop` from this directory.

## Cross-service session contract

Other business services are not yet implemented, so no routes for them are exposed. For future services, independently verify signature, issuer, audience and expiration and consult an authoritative current session-version/account-status decision before accepting a protected business operation. Identity currently enforces this for its own routes. Do not rely on client-supplied identity/role headers, nor on the presence of an auth_version claim alone. Define the internal Identity session-validation interface and availability/cache rules jointly when the next business service is integrated. Band membership authorization remains the downstream service's responsibility using authoritative Identity state. No cross-service validation endpoint is implemented by this Gateway-only change.

## Release checks

Automated tests cover the route catalog, JWT claim contract, security filters, CORS, rate-limit failure/denial/allow decisions, upstream error mapping and simulated Identity forwarding using ephemeral test keys and mocked downstream responses. They do not connect to real Redis or Identity. Run `mvn clean package`, then perform the manual review-only Bruno and Redis health checks; do not run against actual data. See [release checklist](RELEASE-CHECKLIST.md). Production deployment will require real Redis security, verified TLS, network policies, login abuse policy, dependency review and the outstanding Identity release items.

The local implementation is not production-ready. Do not expose it externally or point it at actual records.
