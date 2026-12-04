# Identity Service — database migration profiles

The default configuration and the `prod` profile load only schema migrations from `classpath:db/migrations`. The development fixtures (V5–V8) remain byte-for-byte unchanged in `src/dev/db/migrations`, outside the Maven main resource directory. They are not included in the production application JAR.

## Existing development database

From the `services/identity-service` directory, load your local environment configuration as usual, then explicitly activate the development profile:

```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Alternatively, set `SPRING_PROFILES_ACTIVE=dev` in your local run configuration. If the working directory is not the Identity Service directory, set `IDENTITY_DEV_MIGRATIONS_PATH` to the absolute path of its `src/dev/db/migrations` directory.

Flyway validates the original migration versions, names and contents. Existing development histories continue to resolve the same V5–V8 scripts; the files have only been relocated. Do not change previously applied migration contents, erase the history table, or use Flyway repair to hide missing scripts.

## Production / fresh deployment

Use a separate, fresh production database/schema and deploy only the packaged application. Activate `prod` explicitly (or use the safe default). Do not copy development fixture files or override Flyway locations with development paths. Even if `dev` and `prod` are both active, the built-in configuration excludes development fixtures.

Production loads V1-V4 and V9-V14, then any future shared migrations. The version gap is intentional. Never switch a migrated production database to the dev profile or promote a seeded development database into production. Validation should reject a previously seeded development history if started with production-only locations. V11 adds band uniqueness, 255-character role descriptions and same-band membership constraints; V12 adds account authentication versions; V13 adds transactional audit events. V14 renames the membership primary key and sequence and adds the band foreign-key cascade while preserving the original V4 checksum. The earlier disposable production review database used a modified V4 and must be replaced with a fresh disposable database for retesting; never repair its checksum to conceal the mismatch.

The current V9 migration expects the configured identity schema to be `auth`, as in the local infrastructure configuration. A fresh production database contains no users or bands. V10 creates a persistent bootstrap completion marker. No default passwords or automatic production administrators are supplied.

## First platform administrator (operator-only)

Only use this command on a dedicated, newly migrated production-intended database, never on the seeded development database. It requires the same Identity database environment variables as the service, with `IDENTITY_DB_SCHEMA=auth` and the explicit `SPRING_PROFILES_ACTIVE=prod` environment setting. Use a trusted operator workstation and verified TLS for remote PostgreSQL (the command enforces `sslmode=verify-full` for non-loopback hosts).

1. Build the executable JAR from a clean checkout (`mvn clean package`). Do not build a release artifact from a workspace containing ignored local password-hashing helpers or test keys under `src/main`. Inspect the artifact for unexpected classes or resources. Configure the production-intended database and the required JWT key/issuer environment variables.
2. Start Identity with the `prod` profile to apply/validate the shared migrations, then stop the service while provisioning the administrator.
3. In an interactive terminal, set `SPRING_PROFILES_ACTIVE=prod` and run:

```powershell
java "-Duser.timezone=UTC" -jar target/identity-service-0.0.1-SNAPSHOT.jar --bootstrap-admin
```

4. Confirm the displayed database name, enter the administrator details and supply a strong password interactively. Passwords require at least 15 characters and must fit BCrypt's 72-byte UTF-8 limit. Do not pass administrator credentials as arguments, pipe them to the command, or place them in source code.
5. On success, start the normal application and sign in with the new administrator. The command exits without starting a web server. It validates Flyway history, refuses nonempty user tables or completed bootstrap state, and atomically inserts the administrator and completion marker in one transaction.

If the command refuses or fails, investigate the database target, migration state and connectivity. Never delete the marker or clear database data to retry. A separately authorized recovery procedure is required if an established administrator is lost.

Use a canonical JVM timezone such as UTC for operator commands. PostgreSQL 18.4 rejected the legacy JVM timezone alias `Asia/Calcutta` during local release review (SQLSTATE 22023); set `-Duser.timezone=UTC` before `-jar` rather than changing database authentication or migration settings.

## Verification

For persistent local real-data onboarding, use the separate [local live infrastructure guide](../../infrastructure/docker/live/README.md), `identity-live.env.example` and `start-identity-live.ps1`. This environment is localhost-only and must never be used for disposable fixture tests. Complete the remaining release and backup/restore checks before entering actual member data.

For the copied development-history review, copy `identity-dev-review.env.example` to `.env.dev-review` and configure the disposable keys/password. Run `./start-identity-review.ps1 -Mode dev`; this targets only `identity_dev_review` on port 55432 and starts the service on port 18082 with the dev profile. The launcher resolves the development migrations directory from the service folder.

For the disposable local review database only, copy `identity-review.env.example` to `.env.review`, set the temporary RSA key paths and leave the database password empty to prompt (or store the disposable password privately in the ignored file). Start the previously created review container and run `./start-identity-review.ps1` in PowerShell. The launcher validates the expected isolated database and service ports, reads literal key-value settings without executing them, checks the JAR and key files, starts on loopback with UTC, and restores the previous process environment on exit. Never repurpose this configuration for production or the regular development database.

Run the complete test suite from the service directory:

```powershell
mvn clean test
```

The latest clean suite passed 57 tests, including ephemeral RSA JWT tests, authorization, bootstrap, migration profiles, update services, error handling and an isolated application context. The earlier V13 disposable review passed bootstrap, all 22 Bruno requests twice, and audit persistence. The copied development database upgrade through V14 passed according to the operator. A fresh V14 production-profile retest is pending: use `.env.prod-v14-review` (from `identity-prod-v14-review.env.example`) and `./start-identity-review.ps1 -Mode prod-v14`; after migrations, stop the application and use the same launcher with `-Bootstrap` for interactive administrator provisioning. Never run these checks against the live production database.

See [RELEASE-CHECKLIST.md](RELEASE-CHECKLIST.md) for the remaining manual integration gate and [the Bruno collection](../../tests/bruno/identity-v1/README.md) for local API verification.
