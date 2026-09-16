$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot 'ensure-node.ps1')
Set-Location (Join-Path $projectRoot 'frontend')
& npm.cmd start

