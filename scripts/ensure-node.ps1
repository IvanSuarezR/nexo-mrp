$ErrorActionPreference = 'Stop'

$requiredVersion = [Version]'24.15.0'
$bundledVersion = '24.21.0'
$projectRoot = Split-Path -Parent $PSScriptRoot
$localNode = Join-Path $projectRoot ".tools\node-v$bundledVersion-win-x64"

function Get-NodeVersion {
    try {
        $raw = (& node --version 2>$null).TrimStart('v')
        return [Version]$raw
    } catch {
        return $null
    }
}

$installedVersion = Get-NodeVersion
if ($installedVersion -and $installedVersion -ge $requiredVersion) {
    Write-Host "Node.js $installedVersion disponible."
    return
}

if (-not (Test-Path -LiteralPath (Join-Path $localNode 'node.exe'))) {
    $toolsDirectory = Join-Path $projectRoot '.tools'
    $archive = Join-Path $toolsDirectory "node-v$bundledVersion-win-x64.zip"
    New-Item -ItemType Directory -Force -Path $toolsDirectory | Out-Null
    Write-Host "Descargando Node.js $bundledVersion LTS para este proyecto..."
    Invoke-WebRequest -Uri "https://nodejs.org/dist/v$bundledVersion/node-v$bundledVersion-win-x64.zip" -OutFile $archive
    Expand-Archive -LiteralPath $archive -DestinationPath $toolsDirectory -Force
    Remove-Item -LiteralPath $archive
}

$env:Path = "$localNode;$env:Path"
Write-Host "Usando Node.js local $(& node --version)."

