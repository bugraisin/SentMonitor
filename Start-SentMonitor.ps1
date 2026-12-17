param([switch]$Build, [switch]$Mongo)
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    if ($Build -or !(Test-Path 'sentmonitor-server/target/sentmonitor-1.0.0-local.jar')) {
        Push-Location sentmonitor-ui
        try {
            npm.cmd ci --no-fund --no-audit
            if ($LASTEXITCODE) { throw 'Dependency installation failed' }
            npm.cmd run build
            if ($LASTEXITCODE) { throw 'Dashboard build failed' }
        } finally { Pop-Location }
        .\mvnw.cmd clean verify
        if ($LASTEXITCODE) { throw 'Java build failed' }
    }
    $options = @('-jar','sentmonitor-server/target/sentmonitor-1.0.0-local.jar')
    if ($Mongo) {
        docker compose up -d --wait
        if ($LASTEXITCODE) { throw 'MongoDB startup failed' }
        $options += '--sentmonitor.mongo=mongodb://127.0.0.1:27817'
    }
    Write-Host 'Open http://127.0.0.1:8787 after Spring Boot starts. Press Ctrl+C to stop.'
    java @options
} finally { Pop-Location }
