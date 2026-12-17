param([switch]$Mongo)
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    $options = @('-jar', 'sentmonitor-1.0.0-local.jar')
    if ($Mongo) {
        docker compose up -d --wait
        if ($LASTEXITCODE) { throw 'MongoDB failed to start' }
        $options += '--sentmonitor.mongo=mongodb://127.0.0.1:27817'
    }
    Write-Host 'Open http://127.0.0.1:8787 after startup. Press Ctrl+C to stop.'
    java @options
} finally { Pop-Location }
