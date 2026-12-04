$ErrorActionPreference = 'Stop'
$envFile = Join-Path $PSScriptRoot '.env.review'
$jar = Join-Path $PSScriptRoot 'target/gateway-service-0.0.1-SNAPSHOT.jar'
$expected = @{
    GATEWAY_PORT='18080'; GATEWAY_IDENTITY_URL='http://127.0.0.1:18083'
    GATEWAY_JWT_ISSUER='identity-prod-v14-review'; GATEWAY_JWT_AUDIENCE='thekkekkara-insiders-api'
}
$allowed = @($expected.Keys) + @('GATEWAY_JWT_PUBLIC_KEY_PATH','GATEWAY_LOGIN_MAX_ATTEMPTS','GATEWAY_LOGIN_WINDOW_SECONDS','GATEWAY_CORS_ALLOWED_ORIGINS')
$config = @{}
foreach ($line in Get-Content -LiteralPath $envFile) {
    if ($line.Trim() -eq '' -or $line.TrimStart().StartsWith('#')) { continue }
    $parts = $line.Split('=', 2)
    if ($parts.Count -ne 2 -or $parts[0] -notin $allowed -or $config.ContainsKey($parts[0])) { throw 'Invalid or duplicate gateway setting.' }
    $config[$parts[0]] = $parts[1]
}
foreach ($key in $expected.Keys) {
    if ($config[$key] -cne $expected[$key]) { throw "Unexpected review configuration for $key." }
}
$config['GATEWAY_LOGIN_MAX_ATTEMPTS'] = if ($config['GATEWAY_LOGIN_MAX_ATTEMPTS']) { $config['GATEWAY_LOGIN_MAX_ATTEMPTS'] } else { '10' }
$config['GATEWAY_LOGIN_WINDOW_SECONDS'] = if ($config['GATEWAY_LOGIN_WINDOW_SECONDS']) { $config['GATEWAY_LOGIN_WINDOW_SECONDS'] } else { '60' }
if (-not $config.ContainsKey('GATEWAY_CORS_ALLOWED_ORIGINS')) { $config['GATEWAY_CORS_ALLOWED_ORIGINS'] = '' }
if ([string]::IsNullOrWhiteSpace($config['GATEWAY_JWT_PUBLIC_KEY_PATH'])) {
    $config['GATEWAY_JWT_PUBLIC_KEY_PATH'] = Read-Host 'Absolute path to disposable Identity public.pem'
}
$config['GATEWAY_JWT_PUBLIC_KEY_PATH'] = [Environment]::ExpandEnvironmentVariables($config['GATEWAY_JWT_PUBLIC_KEY_PATH'])
if (-not (Test-Path -LiteralPath $config['GATEWAY_JWT_PUBLIC_KEY_PATH'] -PathType Leaf)) { throw 'The disposable public key file is missing.' }
if (-not (Test-Path -LiteralPath $jar -PathType Leaf)) { throw 'Build Gateway first with mvn clean package.' }
$previous = @{}
try {
    foreach ($key in $config.Keys) {
        $previous[$key] = [Environment]::GetEnvironmentVariable($key, 'Process')
        [Environment]::SetEnvironmentVariable($key, $config[$key], 'Process')
    }
    & java '-Duser.timezone=UTC' -jar $jar '--server.address=127.0.0.1' '--server.port=18080' `
        '--gateway.identity.base-url=http://127.0.0.1:18083' '--spring.data.redis.host=127.0.0.1' '--spring.data.redis.port=56379'
    if ($LASTEXITCODE -ne 0) { throw "Gateway exited with code $LASTEXITCODE." }
} finally {
    foreach ($key in $previous.Keys) { [Environment]::SetEnvironmentVariable($key, $previous[$key], 'Process') }
}
