param([ValidateSet('prod','dev','prod-v14')][string]$Mode = 'prod', [switch]$Bootstrap)
$ErrorActionPreference = 'Stop'
$envFile = Join-Path $PSScriptRoot $(switch ($Mode) { 'dev' { '.env.dev-review' } 'prod-v14' { '.env.prod-v14-review' } default { '.env.review' } })
if ($Bootstrap -and $Mode -eq 'dev') { throw 'Bootstrap requires a fresh production-profile review database.' }
$jar = Join-Path $PSScriptRoot 'target/identity-service-0.0.1-SNAPSHOT.jar'
$expected = @{
    IDENTITY_DB_HOST='127.0.0.1'; IDENTITY_DB_PORT='55432'; IDENTITY_DB_NAME='identity_review'
    IDENTITY_DB_SCHEMA='auth'; IDENTITY_DB_USER='identity_review_user'; SERVER_PORT='18081'
    SPRING_PROFILES_ACTIVE='prod'; JWT_ISSUER='identity-review'
}
if ($Mode -eq 'dev') {
    $expected['IDENTITY_DB_NAME'] = 'identity_dev_review'
    $expected['SERVER_PORT'] = '18082'
    $expected['SPRING_PROFILES_ACTIVE'] = 'dev'
    $expected['JWT_ISSUER'] = 'identity-dev-review'
}
if ($Mode -eq 'prod-v14') {
    $expected['IDENTITY_DB_NAME'] = 'identity_prod_v14_review'
    $expected['SERVER_PORT'] = '18083'
    $expected['JWT_ISSUER'] = 'identity-prod-v14-review'
}
$allowed = @($expected.Keys) + @('IDENTITY_DB_PASSWORD','JWT_PRIVATE_KEY_PATH','JWT_PUBLIC_KEY_PATH')
$config = @{}
foreach ($line in Get-Content -LiteralPath $envFile) {
    if ($line.Trim() -eq '' -or $line.TrimStart().StartsWith('#')) { continue }
    $parts = $line.Split('=', 2)
    if ($parts.Count -ne 2 -or $parts[0] -notin $allowed -or $config.ContainsKey($parts[0])) {
        throw 'Invalid or duplicate setting in review environment file.'
    }
    $config[$parts[0]] = $parts[1]
}
foreach ($key in $expected.Keys) {
    if ($config[$key] -cne $expected[$key]) { throw "Unexpected review configuration for $key." }
}
foreach ($key in @('JWT_PRIVATE_KEY_PATH','JWT_PUBLIC_KEY_PATH')) {
    $config[$key] = [Environment]::ExpandEnvironmentVariables([string]$config[$key])
    if (-not (Test-Path -LiteralPath $config[$key] -PathType Leaf)) { throw "Missing key file for $key." }
}
if (-not (Test-Path -LiteralPath $jar -PathType Leaf)) { throw 'Build the Identity JAR first with mvn clean package.' }
if ([string]::IsNullOrWhiteSpace($config['IDENTITY_DB_PASSWORD'])) {
    $config['IDENTITY_DB_PASSWORD'] = Read-Host 'Test database password' -MaskInput
}
$previous = @{}
if ($Mode -eq 'dev') {
    $config['IDENTITY_DEV_MIGRATIONS_PATH'] = Join-Path $PSScriptRoot 'src/dev/db/migrations'
    if (-not (Test-Path -LiteralPath $config['IDENTITY_DEV_MIGRATIONS_PATH'] -PathType Container)) { throw 'Missing development migrations directory.' }
}
try {
    foreach ($key in $config.Keys) {
        $previous[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
        [Environment]::SetEnvironmentVariable($key, $config[$key], 'Process')
    }
    if ($Bootstrap) {
        & java '-Duser.timezone=UTC' -jar $jar '--bootstrap-admin'
    } else {
        & java '-Duser.timezone=UTC' -jar $jar '--server.address=127.0.0.1'
    }
    if ($LASTEXITCODE -ne 0) { throw "Identity exited with code $LASTEXITCODE." }
} finally {
    foreach ($key in $previous.Keys) { [Environment]::SetEnvironmentVariable($key, $previous[$key], 'Process') }
}
