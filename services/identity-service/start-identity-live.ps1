param([switch]$Bootstrap, [switch]$CheckConnection)
$ErrorActionPreference = 'Stop'
if ($Bootstrap -and $CheckConnection) { throw 'Choose either bootstrap or connection check.' }
$envFile = Join-Path $PSScriptRoot '.env.live'
$jar = Join-Path $PSScriptRoot 'target/identity-service-0.0.1-SNAPSHOT.jar'
$expected = @{
    IDENTITY_DB_HOST='127.0.0.1'; IDENTITY_DB_PORT='55433'; IDENTITY_DB_NAME='insiders_live'
    IDENTITY_DB_SCHEMA='auth'; IDENTITY_DB_USER='identity_live_user'; SERVER_PORT='18084'
    SPRING_PROFILES_ACTIVE='prod'; JWT_ISSUER='thekkekkara-insiders-live'
}
$allowed = @($expected.Keys) + @('IDENTITY_DB_PASSWORD','JWT_PRIVATE_KEY_PATH','JWT_PUBLIC_KEY_PATH')
$config = @{}
foreach ($line in Get-Content -LiteralPath $envFile) {
    if ($line.Trim() -eq '' -or $line.TrimStart().StartsWith('#')) { continue }
    $parts = $line.Split('=', 2)
    if ($parts.Count -ne 2 -or $parts[0] -notin $allowed -or $config.ContainsKey($parts[0])) { throw 'Invalid or duplicate setting in .env.live.' }
    $config[$parts[0]] = $parts[1]
}
foreach ($key in $expected.Keys) {
    if ($config[$key] -cne $expected[$key]) { throw "Unexpected local live configuration for $key." }
}
foreach ($key in @('JWT_PRIVATE_KEY_PATH','JWT_PUBLIC_KEY_PATH')) {
    $config[$key] = [Environment]::ExpandEnvironmentVariables([string]$config[$key])
    if (-not (Test-Path -LiteralPath $config[$key] -PathType Leaf)) { throw "Missing key file for $key." }
}
if (-not (Test-Path -LiteralPath $jar -PathType Leaf)) { throw 'Build the Identity JAR first with mvn clean package.' }
if ([string]::IsNullOrWhiteSpace($config['IDENTITY_DB_PASSWORD'])) { $config['IDENTITY_DB_PASSWORD'] = Read-Host 'Live Identity database role password' -MaskInput }
if ([string]::IsNullOrWhiteSpace($config['IDENTITY_DB_PASSWORD'])) { throw 'A database password is required.' }
$config['SPRING_DATASOURCE_PASSWORD'] = $config['IDENTITY_DB_PASSWORD']
$config['SPRING_FLYWAY_PASSWORD'] = $config['IDENTITY_DB_PASSWORD']
$previous = @{}
try {
    foreach ($key in $config.Keys) {
        $previous[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
        [Environment]::SetEnvironmentVariable($key, $config[$key], 'Process')
    }
    if ($CheckConnection) {
        $driverEntry = @(jar tf $jar | Where-Object { $_ -match '^BOOT-INF/lib/postgresql-[0-9][^/]*\.jar$' })
        if ($driverEntry.Count -ne 1) { throw 'Could not identify the packaged PostgreSQL driver.' }
        $driverName = [IO.Path]::GetFileName($driverEntry[0])
        $driverVersion = $driverName.Substring('postgresql-'.Length, $driverName.Length - 'postgresql-'.Length - '.jar'.Length)
        $driver = Join-Path $env:USERPROFILE ".m2/repository/org/postgresql/postgresql/$driverVersion/$driverName"
        if (-not (Test-Path -LiteralPath $driver -PathType Leaf)) { throw 'The matching PostgreSQL JDBC driver is not in the local Maven cache.' }
        & java '-Duser.timezone=UTC' --class-path $driver (Join-Path $PSScriptRoot 'tools/LiveDatabaseConnectionCheck.java')
    } elseif ($Bootstrap) {
        & java '-Duser.timezone=UTC' -jar $jar '--bootstrap-admin'
    } else {
        # Identity V1 does not use Redis yet. A live Redis instance will be added when required.
        & java '-Duser.timezone=UTC' -jar $jar '--server.address=127.0.0.1' '--server.port=18084' `
            '--spring.profiles.active=prod' '--spring.datasource.url=jdbc:postgresql://127.0.0.1:55433/insiders_live?currentSchema=auth' `
            '--spring.datasource.username=identity_live_user' '--spring.flyway.locations=classpath:db/migrations' `
            '--spring.flyway.url=jdbc:postgresql://127.0.0.1:55433/insiders_live?currentSchema=auth' '--spring.flyway.user=identity_live_user' `
            '--spring.flyway.default-schema=auth' '--spring.flyway.schemas=auth' '--spring.flyway.enabled=true' `
            '--spring.flyway.validate-on-migrate=true' '--spring.flyway.clean-disabled=true' '--management.health.redis.enabled=false'
    }
    if ($LASTEXITCODE -ne 0) { throw "Identity exited with code $LASTEXITCODE." }
} finally {
    foreach ($key in $previous.Keys) { [Environment]::SetEnvironmentVariable($key, $previous[$key], 'Process') }
}
