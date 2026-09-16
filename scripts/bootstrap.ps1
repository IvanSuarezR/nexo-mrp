$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot 'ensure-node.ps1')

Write-Host 'Instalando dependencias del frontend...'
Push-Location (Join-Path $projectRoot 'frontend')
try {
    & npm.cmd ci
    if ($LASTEXITCODE -ne 0) { throw 'npm ci falló' }
} finally {
    Pop-Location
}

Write-Host 'Descargando dependencias de Maven y ejecutando pruebas del backend...'
Push-Location (Join-Path $projectRoot 'backend')
try {
    & .\mvnw.cmd -B -ntp test
    if ($LASTEXITCODE -ne 0) { throw 'Las pruebas del backend fallaron' }
} finally {
    Pop-Location
}

Write-Host 'Entorno preparado correctamente.'

