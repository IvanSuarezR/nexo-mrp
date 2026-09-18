$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location (Join-Path $projectRoot 'backend')

$envFile = Join-Path $projectRoot '.env'
if (-not (Test-Path $envFile)) {
    throw "No se encontro $envFile. Crea el archivo .env con las credenciales de PostgreSQL."
}

Get-Content $envFile | ForEach-Object {
    if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*?)\s*$') {
        [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim().Trim('"'''), 'Process')
    }
}

$database = if ($env:POSTGRES_DB) { $env:POSTGRES_DB } else { 'nexomrp' }
$username = if ($env:POSTGRES_USER) { $env:POSTGRES_USER } else { 'nexomrp' }
$password = if ($null -ne $env:POSTGRES_PASSWORD) { $env:POSTGRES_PASSWORD } else { 'nexomrp_dev' }

$env:SPRING_PROFILES_ACTIVE = 'postgres'
$env:DB_URL = "jdbc:postgresql://localhost:5432/$database"
$env:DB_USERNAME = $username
$env:DB_PASSWORD = $password

& .\mvnw.cmd clean spring-boot:run "-Dspring-boot.run.profiles=postgres"

