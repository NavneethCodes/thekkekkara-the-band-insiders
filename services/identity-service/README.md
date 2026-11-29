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

Production loads V1-V4 and V9-V13, then any future shared migrations. The version gap is intentional. Never switch a migrated production database to the dev profile or promote a seeded development database into production. Validation should reject a previously seeded development history if started with production-only locations. V11 adds band uniqueness, 255-character role descriptions and same-band membership constraints; V12 adds account authentication versions; V13 adds transactional audit events.

The current V9 migration expects the configured identity schema to be `auth`, as in the local infrastructure configuration. A fresh production database contains no users or bands. V10 creates a persistent bootstrap completion marker. No default passwords or automatic production administrators are supplied.

## First platform administrator (operator-only)

Only use this command on a dedicated, newly migrated production-intended database, never on the seeded development database. It requires the same Identity database environment variables as the service, with `IDENTITY_DB_SCHEMA=auth` and the explicit `SPRING_PROFILES_ACTIVE=prod` environment setting. Use a trusted operator workstation and verified TLS for remote PostgreSQL (the command enforces `sslmode=verify-full` for non-loopback hosts).

1. Build the executable JAR from a clean checkout (`mvn clean package`). Do not build a release artifact from a workspace containing ignored local password-hashing helpers or test keys under `src/main`. Inspect the artifact for unexpected classes or resources. Configure the production-intended database and the required JWT key/issuer environment variables.
2. Start Identity with the `prod` profile to apply/validate the shared migrations, then stop the service while provisioning the administrator.
3. In an interactive terminal, set `SPRING_PROFILES_ACTIVE=prod` and run:

```powershell
java -jar target/identity-service-0.0.1-SNAPSHOT.jar --bootstrap-admin
```

4. Confirm the displayed database name, enter the administrator details and supply a strong password interactively. Passwords require at least 15 characters and must fit BCrypt's 72-byte UTF-8 limit. Do not pass administrator credentials as arguments, pipe them to the command, or place them in source code.
5. On success, start the normal application and sign in with the new administrator. The command exits without starting a web server. It validates Flyway history, refuses nonempty user tables or completed bootstrap state, and atomically inserts the administrator and completion marker in one transaction.

If the command refuses or fails, investigate the database target, migration state and connectivity. Never delete the marker or clear database data to retry. A separately authorized recovery procedure is required if an established administrator is lost.

## Verification

Run the complete test suite from the service directory:

```powershell
mvn clean test
```

The latest clean suite passed 51 tests, including ephemeral RSA JWT tests, authorization, bootstrap, migration profiles, update services, error handling and an isolated application context. Before release, independently verify migrations and administrator provisioning on an empty disposable PostgreSQL `auth` schema, concurrency/rollback behavior, audit persistence and the existing development history using the `dev` profile. Never run these checks against the live production database.

See [RELEASE-CHECKLIST.md](RELEASE-CHECKLIST.md) for the remaining manual integration gate and [the Bruno collection](../../tests/bruno/identity-v1/README.md) for local API verification.
