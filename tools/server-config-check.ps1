# Checks that a client on a dedicated server follows the server config live (config/ServerConfigSync):
#  1. starts the dev server on a world of its own (-PaaWorld) and waits for "Done";
#  2. starts the dev client joined to it (-PaaJoin) with debug/JoinCheck waiting for new values (-PaaJoinCheck);
#  3. once the client has joined, rewrites the Static Boots and dowsing values in that world's server config;
#  4. waits for the client's "Join check: PASS" or "FAIL", then stops both.
# Usage, from the project root: powershell -ExecutionPolicy Bypass -File tools\server-config-check.ps1
# Exit code 0 on PASS. Logs go to build\config-check\. It refuses to start if port 25565 is taken or a dev client
# is already running (every client run shares run/).

param(
    [string]$World = "config_check",
    [int]$TimeoutSeconds = 600
)

$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
Set-Location $root
$logs = Join-Path $root "build\config-check"
New-Item -ItemType Directory -Force $logs | Out-Null
$serverLog = Join-Path $logs "server.log"
$clientLog = Join-Path $logs "client.log"

if (Get-NetTCPConnection -LocalPort 25565 -State Listen -ErrorAction SilentlyContinue) {
    Write-Output "Port 25565 is taken (another dev server?); not starting."
    exit 2
}
$clients = Get-CimInstance Win32_Process -Filter "Name like 'java%'" |
        Where-Object { $_.CommandLine -match "net\.minecraft\.client\.main\.Main" -or $_.CommandLine -match "altered_aether\.tour" }
if ($clients) {
    Write-Output "A dev client is already running (pid $($clients.ProcessId -join ', ')); not starting."
    exit 2
}

# the values the client is to end up with, against the defaults the world starts on
$fall = 1.5; $jump = 0.25; $knockback = 0.75; $range = 512
$wanted = "$fall,$jump,$knockback,$range"

function Wait-For([string]$file, [string]$pattern, [string]$failPattern, [int]$seconds) {
    $until = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $until) {
        if (Test-Path $file) {
            $text = Get-Content $file -Raw -ErrorAction SilentlyContinue
            if ($text -match $pattern) { return $Matches[0] }
            if ($failPattern -and $text -match $failPattern) { return "FAILED: " + $Matches[0] }
        }
        Start-Sleep -Seconds 2
    }
    return "TIMEOUT"
}

function Stop-Run($process) {
    if ($process -and -not $process.HasExited) {
        & taskkill /PID $process.Id /T /F | Out-Null
    }
}

$server = $null; $client = $null; $result = 1
try {
    # a fresh world each time, so its server config starts at the defaults
    $worldDir = Join-Path $root "run-server\$World"
    if (Test-Path $worldDir) { Remove-Item -Recurse -Force $worldDir }
    $server = Start-Process -FilePath "cmd.exe" -ArgumentList "/c", "gradlew.bat runServer -PaaWorld=$World > `"$serverLog`" 2>&1" `
            -PassThru -WindowStyle Hidden
    $done = Wait-For $serverLog 'Done \([0-9.]+s\)' 'FAILED TO BIND|Failed to initialize server|BUILD FAILED' $TimeoutSeconds
    Write-Output "Server: $done"
    if ($done -notmatch '^Done') { throw "the server didn't start" }
    $toml = Join-Path $worldDir "serverconfig\altered_aether-server.toml"
    if (-not (Test-Path $toml)) { throw "no server config at $toml" }

    $client = Start-Process -FilePath "cmd.exe" -ArgumentList "/c", "gradlew.bat runClient -PaaJoin=localhost:25565 -PaaJoinCheck=$wanted > `"$clientLog`" 2>&1" `
            -PassThru -WindowStyle Hidden
    $joined = Wait-For $clientLog 'Join check: joined[^\r\n]*' 'ERROR DISPLAY|primary monitor|Crash report|BUILD FAILED' $TimeoutSeconds
    Write-Output "Client: $joined"
    if ($joined -notmatch '^Join check') { throw "the client didn't join" }

    # edit the file as an admin would; the server's file watcher reloads it
    $text = Get-Content $toml -Raw
    $text = $text -replace '(?m)^(\s*static_boots_fall\s*=\s*).*$', "`${1}$fall"
    $text = $text -replace '(?m)^(\s*static_boots_jump\s*=\s*).*$', "`${1}$jump"
    $text = $text -replace '(?m)^(\s*static_boots_knockback\s*=\s*).*$', "`${1}$knockback"
    $text = $text -replace '(?m)^(\s*dowsing_range\s*=\s*).*$', "`${1}$range"
    [System.IO.File]::WriteAllText($toml, $text)
    Write-Output "Edited $toml"

    $verdict = Wait-For $clientLog 'Join check: (PASS|FAIL)[^\r\n]*' $null 180
    Write-Output "Client: $verdict"
    if ($verdict -match 'PASS') { $result = 0 }
} catch {
    Write-Output "Config check stopped: $_"
} finally {
    Stop-Run $client
    Stop-Run $server
}
exit $result
