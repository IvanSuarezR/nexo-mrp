$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $projectRoot '.env'

if (Test-Path $envFile) {
    Get-Content $envFile | ForEach-Object {
        if ($_ -match '^(?!#)\s*([A-Za-z_][A-Za-z0-9_]*)=(.*)\s*$') {
            $name = $matches[1]
            $value = $matches[2].Trim()
            [System.Environment]::SetEnvironmentVariable($name, $value, 'Process')
        }
    }
}

Set-Location (Join-Path $projectRoot 'backend')
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.10'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
& .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"

