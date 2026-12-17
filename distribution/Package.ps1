$ErrorActionPreference = 'Stop'
Push-Location (Split-Path $PSScriptRoot -Parent)
try {
    $path = 'release/SentMonitor-1.0.0-local'
    New-Item -ItemType Directory -Force -Path $path | Out-Null
    Copy-Item -LiteralPath 'sentmonitor-server/target/sentmonitor-1.0.0-local.jar','sentmonitor-example/target/example.jar','compose.yaml','compose.kafka.yaml','distribution/Run.ps1','distribution/README.txt' -Destination $path
    New-Item -ItemType Directory -Force -Path "$path/docs" | Out-Null
    Copy-Item -Path 'docs/*.md' -Destination "$path/docs"
    Compress-Archive -LiteralPath "$path/sentmonitor-1.0.0-local.jar","$path/example.jar","$path/compose.yaml","$path/compose.kafka.yaml","$path/Run.ps1","$path/README.txt","$path/docs" -DestinationPath "$path.zip" -Force
    Get-FileHash -Path "$path.zip" -Algorithm SHA256
} finally { Pop-Location }
