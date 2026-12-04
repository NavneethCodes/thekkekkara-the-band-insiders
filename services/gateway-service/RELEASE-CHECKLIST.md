# Gateway V1 release review

## Implementation

- [x] Java 25 / Boot 4.1.3 / Spring Cloud Gateway MVC.
- [x] Local health and review-only downstream target.
- [x] 27 explicit Identity routes, shared route/access catalog and default deny.
- [x] RSA public-key verification and Identity claim contract.
- [x] Redis-backed login limiter, local CORS, transport timeout/error policy.
- [x] No client-provided identity/forwarding metadata trusted; downstream bearer token retained.
- [x] Test-only simulated upstream forwarding and security/operational unit tests.
- [x] Dedicated local Redis Compose and review launcher.

## Operator runtime validation (pending)

1. Start Docker Desktop, disposable Identity V14 on 18083, dedicated review Redis on 56379 and Gateway on 18080. Verify configured issuer/public key are from the same review instance.
2. Run Gateway health/login/profile using the review Bruno collection. Review only the HTTP status and non-sensitive response fields; do not copy tokens into logs.
3. Confirm normal authenticated Identity route operations with the existing disposable test workflow using the Gateway URL, not live data. Use a single operator and stop on failure. Confirm Redis is healthy and the rate limiter's normal behavior in the isolated environment.
4. Review timeout and service-unavailable behavior using controlled isolated test dependencies or the existing simulated tests; no testing against real member data.
5. Scan the exact packaged artifact for known dependency vulnerabilities; e.g. the existing Trivy workflow with a read-only JAR mount. Review the actual scanned Java archive count and findings. Do not treat a skipped archive as a pass.

## Before public deployment (open)

- Complete the cross-service authoritative session-version contract and actual downstream API authorization when the other services are implemented.
- Define TLS, trusted-proxy configuration, authenticated/private Redis, account-level abuse controls, secrets/rotation, network boundaries, monitoring and backup/recovery. Public login is not deployment-ready merely because the local limiter exists.
- Resolve outstanding Identity production-readiness items and validate actual deployment infrastructure.
- Add integration coverage for each future route and confirm frontend/public-content boundaries. Do not publish unimplemented services.
