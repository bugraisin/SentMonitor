param([switch]$Mongo)
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
$server = $null
try {
    $options = @('-jar', 'sentmonitor-1.0.0-local.jar')
    if ($Mongo) {
        docker compose up -d --wait
        if ($LASTEXITCODE) { throw 'MongoDB failed to start' }
        $options += '--sentmonitor.mongo=mongodb://127.0.0.1:27817'
    }
    $server = Start-Process -FilePath java -ArgumentList $options -WindowStyle Hidden -PassThru -RedirectStandardOutput 'server.log' -RedirectStandardError 'server-errors.log'
    for ($i = 0; $i -lt 60; $i++) {
        if ($server.HasExited) { throw 'Server failed to start. Check server.log and server-errors.log.' }
        if (Select-String -Quiet -Path 'server.log' -SimpleMatch 'Started Server in') { break }
        Start-Sleep -Seconds 1
    }
    if ($i -ge 60) { throw 'Startup timed out. Check server.log.' }
    Write-Host 'SentMonitor is running at http://127.0.0.1:8787. Press Ctrl+C to stop.'
    Write-Host 'The example produces intentional WARN and ERROR events.'
    java -jar example.jar
} finally {
    if ($server -and !$server.HasExited) { $server.Kill(); $server.WaitForExit() }
    Pop-Location
}
