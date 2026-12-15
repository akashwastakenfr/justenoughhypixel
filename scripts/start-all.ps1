#Requires -Version 5.1
<#
    JustEnoughHypixel - local process launcher (no Docker).
    Build artifacts come from the GitHub release bundle; this script only runs them.

    Usage:
      .\scripts\start-all.ps1                  start every role
      .\scripts\start-all.ps1 -Stop            stop everything started by this script
      .\scripts\start-all.ps1 -Only proxy,hub  run a subset (proxy, lobby, hub, island, dungeon-hub, dungeon)
#>
param(
    [switch]$Stop,
    [string[]]$Only = @(),
    [string]$RedisHost = $(if ($env:REDIS_HOST) { $env:REDIS_HOST } else { "127.0.0.1" }),
    [int]$RedisPort = $(if ($env:REDIS_PORT) { [int]$env:REDIS_PORT } else { 6379 }),
    [string]$SqlitePath = $(if ($env:SQLITE_PATH) { $env:SQLITE_PATH } else { "data/justenoughhypixel.db" })
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$pidFile = Join-Path $root ".jeh-pids.json"

if ($Stop) {
    if (Test-Path $pidFile) {
        Get-Content $pidFile | ConvertFrom-Json | ForEach-Object {
            try { Stop-Process -Id $_.Pid -Force -ErrorAction SilentlyContinue } catch {}
            try { & taskkill.exe /PID $_.Pid /T /F 2>$null | Out-Null } catch {}
        }
        Remove-Item $pidFile -Force
    }
    Write-Host "Stopped JustEnoughHypixel processes."
    exit 0
}

$serverJar = Join-Path $root "jars/JustEnoughHypixelServer.jar"
if (-not (Test-Path $serverJar)) {
    Write-Error "jars/JustEnoughHypixelServer.jar not found. Extract the GitHub Actions runtime bundle here first."
}

New-Item -ItemType Directory -Force -Path (Split-Path -Parent (Join-Path $root $SqlitePath)), (Join-Path $root "logs"), (Join-Path $root "data") | Out-Null

# Shared Velocity forwarding secret (generated locally, never committed)
$secretFile = Join-Path $root "forwarding.secret"
if (-not (Test-Path $secretFile)) {
    $bytes = New-Object byte[] 24
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    [Convert]::ToBase64String($bytes) | Set-Content -NoNewline -Encoding ASCII $secretFile
    Write-Host "Generated forwarding.secret"
}

function Test-LocalPort([string]$HostName, [int]$Port) {
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $async = $client.BeginConnect($HostName, $Port, $null, $null)
        if ($async.AsyncWaitHandle.WaitOne(250)) {
            $client.EndConnect($async)
            return $true
        }
        return $false
    } catch {
        return $false
    } finally {
        $client.Close()
    }
}

$roles = [ordered]@{
    "proxy"       = @{ Kind = "velocity"; Jar = "velocity.jar"; Xmx = "384M" }
    "lobby"       = @{ Kind = "role"; Role = "lobby"; Xmx = "320M"; Env = @{ ASCENT_SERVER_NAME = "lobby-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25567" } }
    "hub"         = @{ Kind = "role"; Role = "hub"; Xmx = "640M"; Env = @{ ASCENT_SERVER_NAME = "skyblock-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25566"; ASCENT_SERVER_TYPE = "HUB" } }
    "island"      = @{ Kind = "role"; Role = "island"; Xmx = "1280M"; Env = @{ ASCENT_SERVER_NAME = "island-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25568"; ASCENT_SERVER_TYPE = "ISLAND" } }
    "dungeon-hub" = @{ Kind = "role"; Role = "dungeon-hub"; Xmx = "384M"; Env = @{ ASCENT_SERVER_NAME = "dungeon-hub-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25569"; ASCENT_SERVER_TYPE = "DUNGEON_HUB" } }
    "dungeon"     = @{ Kind = "role"; Role = "dungeon"; Xmx = "512M"; Env = @{ ASCENT_SERVER_NAME = "dungeon-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25570"; ASCENT_SERVER_TYPE = "DUNGEON" } }
}

if ($Only.Count -eq 0) {
    # Friend and party services run inside the proxy JVM now.
    $selected = @("proxy", "lobby", "hub", "island", "dungeon-hub", "dungeon")
} else {
    $selected = $Only
}

$started = @()

# Start the bundled lightweight Redis-compatible broker if nothing is listening.
$redisExe = Join-Path $root "tools/redis/redis-server.exe"
if (-not (Test-LocalPort $RedisHost $RedisPort) -and (Test-Path $redisExe)) {
    $redisLog = Join-Path $root "logs/redis.log"
    $redisArgs = @("--port", "$RedisPort", "--bind", "127.0.0.1", "--save", '""', "--appendonly", "no", "--maxmemory", "32mb")
    $redisProc = Start-Process -FilePath $redisExe -ArgumentList $redisArgs -WorkingDirectory (Split-Path -Parent $redisExe) -PassThru -WindowStyle Hidden -RedirectStandardOutput $redisLog -RedirectStandardError "$redisLog.err"
    $started += [pscustomobject]@{ Role = "redis"; Pid = $redisProc.Id; Log = $redisLog }
    Write-Host ("started {0,-12} pid {1} (bundled ephemeral broker)" -f "redis", $redisProc.Id)
    Start-Sleep -Milliseconds 400
} elseif (-not (Test-LocalPort $RedisHost $RedisPort)) {
    Write-Warning "No Redis-compatible server is listening on $RedisHost`:$RedisPort and tools/redis/redis-server.exe is missing."
}

foreach ($name in $selected) {
    if (-not $roles.Contains($name)) { Write-Warning "Unknown role '$name', skipping"; continue }
    $role = $roles[$name]

    $jvm = @("-Xms64M", "-Xmx$($role.Xmx)", "-XX:+UseG1GC", "-XX:+ExitOnOutOfMemoryError", "--enable-native-access=ALL-UNNAMED")
    if ($role.Kind -eq "velocity") {
        $appArgs = @("-jar", $role.Jar)
    } else {
        $appArgs = @("-cp", "jars/JustEnoughHypixelServer.jar", "fun.ascent.server.Bootstrap", $role.Role)
    }

    # Set child environment, start java.exe directly (so the saved PID is the real
    # process), then restore the previous environment for the next role.
    $wanted = @{
        SQLITE_PATH = $SqlitePath
        REDIS_HOST = $RedisHost
        REDIS_PORT = "$RedisPort"
    }
    if ($role.ContainsKey("Env")) { $role.Env.GetEnumerator() | ForEach-Object { $wanted[$_.Key] = $_.Value } }

    $previous = @{}
    foreach ($key in $wanted.Keys) {
        $previous[$key] = [Environment]::GetEnvironmentVariable($key, "Process")
        [Environment]::SetEnvironmentVariable($key, $wanted[$key], "Process")
    }

    $log = Join-Path $root "logs/$name.log"
    $errLog = Join-Path $root "logs/$name.err.log"
    $allArgs = $jvm + $appArgs
    $proc = Start-Process -FilePath "java" -ArgumentList $allArgs -WorkingDirectory $root -PassThru -WindowStyle Hidden -RedirectStandardOutput $log -RedirectStandardError $errLog

    foreach ($key in $wanted.Keys) {
        [Environment]::SetEnvironmentVariable($key, $previous[$key], "Process")
    }

    $started += [pscustomobject]@{ Role = $name; Pid = $proc.Id; Log = $log }
    Write-Host ("started {0,-12} pid {1} xmx {2}" -f $name, $proc.Id, $role.Xmx)
    Start-Sleep -Milliseconds 400
}

$started | ConvertTo-Json | Set-Content $pidFile
Write-Host "`nLogs in $root\logs (stdout: *.log, stderr: *.err.log). Stop with: .\scripts\start-all.ps1 -Stop"
Write-Host "First launch on a new database fetches the item cache once (~30s); other roles wait for it."
