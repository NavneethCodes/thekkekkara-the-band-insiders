# Insiders local real-data onboarding

This is a persistent, localhost-only PostgreSQL environment for actual Thekkekkara data. It is separate from the development and disposable review databases. It is not a public deployment. Keep the database password, role password, application credentials and signing keys distinct. Complete backup/restore verification and resolve the outstanding Identity release findings before entering actual data.

## 1. Prepare the database secret and volume

From this directory, create `secrets` if it does not exist. Create the administrator password file only once, using a strong unique password saved in a password manager; never share or commit it. PowerShell 7:

```powershell
New-Item -ItemType Directory -Force -Path secrets | Out-Null
if (Test-Path secrets/postgres-admin-password.txt) { throw 'Password file already exists; do not overwrite it.' }
$livePassword = Read-Host 'New live PostgreSQL operator password' -MaskInput
if ($livePassword.Length -lt 16) { throw 'Use at least 16 characters.' }
Set-Content -LiteralPath secrets/postgres-admin-password.txt -Value $livePassword -NoNewline -Encoding utf8
Remove-Variable livePassword
docker volume create insiders-live-postgres-data
docker compose up -d
docker compose ps
```

The external named volume is intentionally separate from Compose lifecycle. Do not delete it. Docker Compose mounts the operator password as a secret file; local file access must still be restricted to the authorized workstation user.

## 2. Prepare the service database role (once)

```powershell
docker exec -it insiders-live-postgres psql -U insiders_live_operator -d insiders_live
```

```sql
CREATE ROLE identity_live_user LOGIN;
\password identity_live_user
CREATE SCHEMA auth AUTHORIZATION identity_live_user;
GRANT CONNECT ON DATABASE insiders_live TO identity_live_user;
\dn
\du
\q
```

Use a separate strong password for the dedicated non-superuser role, and save it privately. If objects already exist, inspect them rather than dropping or recreating them.

## 3. Configure Identity

In `services/identity-service`, copy `identity-live.env.example` to `.env.live` only if the actual file is missing. Preserve the fixed local database and port; leave the role password blank for a masked prompt. Generate a new permanent local signing key pair outside the repository (not in TEMP). Do not overwrite an existing pair.

```powershell
$keyDir = Join-Path $env:LOCALAPPDATA 'ThekkekkaraInsiders/live-keys'
New-Item -ItemType Directory -Force -Path $keyDir | Out-Null
if ((Test-Path "$keyDir/identity-private.pem") -or (Test-Path "$keyDir/identity-public.pem")) { throw 'Existing signing key detected; do not overwrite it.' }
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out "$keyDir/identity-private.pem"
openssl pkey -in "$keyDir/identity-private.pem" -pubout -out "$keyDir/identity-public.pem"
```

Keep keys private, restrict access to the workstation user and store an encrypted recovery copy separately. Never commit or upload key material.

Build the JAR if needed (`mvn clean package`, with other Identity instances stopped) and run `./start-identity-live.ps1`. It starts on localhost:18084, uses the prod profile and validates Flyway history. No fixtures should be applied. Identity currently does not use Redis; its Redis health indicator is disabled for this local-only launcher until dedicated Redis is configured.

If startup reports SQLSTATE 28P01, do not repeatedly reset a known working password. Verify the dedicated role and use `./start-identity-live.ps1 -CheckConnection` for a read-only JDBC connection check. The launcher explicitly sets the same live target and role password for Spring's datasource and Flyway, avoiding inherited settings. This resolved the first live startup failure; the exact earlier override was not established.

Stop the service after verifying a fresh schema and use `./start-identity-live.ps1 -Bootstrap` with the correct database confirmation. Do not run bootstrap again after success. Restart the normal launcher. Use normal authorized application APIs or a separate non-fixture Bruno collection for real data; never point the disposable test workflow at this environment.

## 4. Protect actual data

Before onboarding real members, test an encrypted PostgreSQL backup and restore into a separate throwaway environment. Retain the signing-key recovery copy separately. Do not reuse development credentials or expose the service or database to the internet or LAN. Gateway and deployment controls are a separate milestone. Future cloud migration should restore a verified backup into a dedicated secured cloud database and rotate credentials appropriately.

For shutdown, use `docker compose stop` and Ctrl+C for the application. The external named volume preserves database state; do not delete the volume or overwrite existing credentials. The private configuration is local to this machine.
