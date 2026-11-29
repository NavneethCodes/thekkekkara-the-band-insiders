# Identity V1 release review

## Current verification

- [x] Java 25 clean compilation and 51 automated tests.
- [x] Central authorization and fixed privileged role tiers; protected ownership/system roles.
- [x] Role and user profile update, account status management, current-user password change and session revocation.
- [x] Consistent 400/401/403/404/409 API errors, including the Spring Security filter chain.
- [x] Production/dev migration separation and one-time interactive administrator bootstrap.
- [x] V11 database constraints, V12 authentication version and V13 audit event schema implemented.
- [x] JWT issuer, audience, RSA algorithm and authentication-version checks implemented; no credentials in login/creation DTO logging.
- [x] Band roster response minimizes private account data.
- [x] Local-only Bruno collection generated; runtime execution remains open.
- [x] Maven compiler and JAR packaging configuration exclude the local password hash helper; clean compiled output verified.

## Manual PostgreSQL integration gate

Docker Desktop was unavailable during the implementation run. Do not run release tests on a production database or an existing working band database.

1. Prepare an isolated, disposable local PostgreSQL environment with the Identity `auth` schema and appropriate service role. Use a separate database/volume from existing development data. Set the service's environment variables to that disposable instance.
2. Build from a clean checkout: `mvn clean test`, then `mvn clean package`. Verify the executable JAR contains V1–V4 and V9–V13, but not V5–V8, the local `PasswordHashRunner` helper or any private keys/credentials. Final JAR packaging was blocked in the agent environment by missing Maven dependencies and local cache permissions.
3. Start the normal `prod` profile against the disposable instance to apply the shared schema migrations. No test bands, test users or administrative accounts should appear. Stop the service and follow the operator bootstrap procedure in [README.md](README.md). Confirm the single bootstrap completion marker and normal administrator login. Confirm that another bootstrap attempt is refused and existing users remain unchanged.
4. Verify the development migration history separately on a disposable copy of the old development database using the `dev` profile. Before applying new constraints, inspect the data for duplicate band names and inconsistent role/band references. V11 is designed to stop rather than silently rewrite inconsistent records; resolve any actual data conflicts deliberately before migration. Never delete or repair the migration history to bypass a validation failure.
5. Use the [Bruno collection](../../tests/bruno/identity-v1/README.md) against the disposable instance. Review fixture IDs, role/user updates, assignment, roster privacy, account enable/lock state, password change and login/logout behavior, plus expected status codes. If running cleanup, use only the generated test fixtures.
6. Confirm transactional behavior on PostgreSQL: concurrent membership/role changes preserve band boundaries, ownership and uniqueness; failing mutations do not leave partial records or audit entries. Verify audit events exist for successful changes and contain identifiers/action/timestamp only, not passwords, hashes, tokens or request bodies.
7. Verify that a session invalidated by password changes, account security changes or logout-all is no longer accepted by Identity; reactivation does not resurrect previous session versions. Previously issued tokens without the configured audience and authentication version require re-login after the upgrade.

## Before any public deployment

- [ ] PostgreSQL integration gate above passed and reviewed.
- [ ] Bruno runtime collection verified with a dedicated local environment.
- [ ] Dependency vulnerability review and packaged artifact inspection completed.
- [ ] Production database TLS, secret storage, backup/recovery and audit access/retention policy defined.
- [ ] Gateway enforces inbound JWT validation, rate limits public authentication requests and routing/CORS policies; Identity is not directly exposed to the internet. Downstream services need a shared strategy for current session-version verification. Local Identity invalidation alone cannot revoke a token accepted independently by another service.
- [ ] Any remaining product decisions (ownership transfer/recovery, future custom privilege policy) remain explicitly deferred; no direct owner removal or arbitrary privilege-tier editing is allowed in V1.

Identity code completion is not the same as production readiness. Gateway development follows the Identity integration release gate; deployment follows both services' security gates.
