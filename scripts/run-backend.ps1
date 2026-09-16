$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
Set-Location (Join-Path $projectRoot 'backend')
& .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"

