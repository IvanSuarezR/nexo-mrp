$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location (Join-Path $projectRoot 'backend')

$envFile = Join-Path $projectRoot '.env'
if (-not (Test-Path $envFile)) {
    throw "No se encontro $envFile. Crea el archivo .env con las credenciales de PostgreSQL."
}
# .env.verify.local (opcional, ignorado por git) agrega o reemplaza variables solo en este equipo.
$envFiles = @($envFile, (Join-Path $projectRoot '.env.verify.local')) | Where-Object { Test-Path $_ }

Get-Content $envFiles | ForEach-Object {
    if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*?)\s*$') {
        [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim().Trim('"'''), 'Process')
    }
}

$database = if ($env:POSTGRES_DB) { $env:POSTGRES_DB } elseif ($env:DB_NAME) { $env:DB_NAME } else { 'nexomrp' }
$username = if ($env:POSTGRES_USER) { $env:POSTGRES_USER } elseif ($env:DB_USERNAME) { $env:DB_USERNAME } else { 'nexomrp' }
$password = if ($null -ne $env:POSTGRES_PASSWORD) { $env:POSTGRES_PASSWORD } elseif ($null -ne $env:DB_PASSWORD) { $env:DB_PASSWORD } else { 'nexomrp_dev' }
$hostName = if ($env:DB_HOST) { $env:DB_HOST } else { 'localhost' }
$port = if ($env:DB_PORT) { $env:DB_PORT } elseif ($env:POSTGRES_PORT) { $env:POSTGRES_PORT } else { '5432' }

$env:SPRING_PROFILES_ACTIVE = 'postgres'
if (-not $env:DB_URL) {
    $env:DB_URL = "jdbc:postgresql://${hostName}:${port}/$database"
}
$env:DB_USERNAME = $username
$env:DB_PASSWORD = $password

& .\mvnw.cmd clean spring-boot:run "-Dspring-boot.run.profiles=postgres"

