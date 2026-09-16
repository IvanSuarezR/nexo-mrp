$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot 'ensure-node.ps1')

Push-Location (Join-Path $projectRoot 'backend')
try {
    & .\mvnw.cmd -B -ntp test
    if ($LASTEXITCODE -ne 0) { throw 'Las pruebas del backend fallaron' }
} finally { Pop-Location }

Push-Location (Join-Path $projectRoot 'frontend')
try {
    & npm.cmd test
    if ($LASTEXITCODE -ne 0) { throw 'Las pruebas del frontend fallaron' }
    & npm.cmd run build
    if ($LASTEXITCODE -ne 0) { throw 'La compilación del frontend falló' }
} finally { Pop-Location }

Write-Host 'Todas las verificaciones finalizaron correctamente.'

