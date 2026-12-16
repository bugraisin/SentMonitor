$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    Push-Location sentmonitor-ui
    try {
        npm.cmd ci --no-audit --no-fund
        if ($LASTEXITCODE) { throw 'UI installation failed' }
        npm.cmd run build
        if ($LASTEXITCODE) { throw 'UI compilation failed' }
    } finally { Pop-Location }
    .\mvnw.cmd -B -ntp clean install
    if ($LASTEXITCODE) { throw 'Java verification failed' }
    .\distribution\Package.ps1
} finally { Pop-Location }
