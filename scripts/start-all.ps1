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
            # taskkill /T also stops the java.exe child processes spawned by the hidden PowerShell wrapper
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

$roles = [ordered]@{
    "proxy"       = @{ Kind = "velocity"; Jar = "velocity.jar"; Xmx = "384M" }
    "lobby"       = @{ Kind = "role"; Role = "lobby"; Xmx = "320M"; Port = 25567; Env = @{ ASCENT_SERVER_NAME = "lobby-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25567" } }
    "hub"         = @{ Kind = "role"; Role = "hub"; Xmx = "640M"; Port = 25566; Env = @{ ASCENT_SERVER_NAME = "skyblock-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25566"; ASCENT_SERVER_TYPE = "HUB" } }
    "island"      = @{ Kind = "role"; Role = "island"; Xmx = "1280M"; Port = 25568; Env = @{ ASCENT_SERVER_NAME = "island-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25568"; ASCENT_SERVER_TYPE = "ISLAND" } }
    "dungeon-hub" = @{ Kind = "role"; Role = "dungeon-hub"; Xmx = "384M"; Port = 25569; Env = @{ ASCENT_SERVER_NAME = "dungeon-hub-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25569"; ASCENT_SERVER_TYPE = "DUNGEON_HUB" } }
    "dungeon"     = @{ Kind = "role"; Role = "dungeon"; Xmx = "512M"; Port = 25570; Env = @{ ASCENT_SERVER_NAME = "dungeon-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25570"; ASCENT_SERVER_TYPE = "DUNGEON" } }
}

if ($Only.Count -eq 0) {
    # Friend and party services run inside the proxy JVM now.
    $selected = @("proxy", "lobby", "hub", "island", "dungeon-hub", "dungeon")
} else {
    $selected = $Only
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

$started = @()

# Start the bundled lightweight Redis-compatible broker if nothing is listening.
$redisExe = Join-Path $root "tools/redis/redis-server.exe"
if (-not (Test-LocalPort $RedisHost $RedisPort) -and (Test-Path $redisExe)) {
    $redisLog = Join-Path $root "logs/redis.log"
    $redisArgs = @("--port", "$RedisPort", "--bind", "127.0.0.1", "--save", '""', "--appendonly", "no", "--maxmemory", "32mb")
    $redisProc = Start-Process -FilePath $redisExe -ArgumentList $redisArgs -WorkingDirectory (Split-Path -Parent $redisExe) -PassThru -WindowStyle Hidden -RedirectStandardOutput $redisLog -RedirectStandardError "$redisLog.err"
    $started += [pscustomobject]@{ Role = "redis"; Pid = $redisProc.Id; Log = $redisLog }
    Write-Host ("started {0,-12} pid {1} (bundled ephemeral broker)" -f "redis", $redisProc.Id)
    Start-Sleep -Milliseconds 500
} elseif (-not (Test-LocalPort $RedisHost $RedisPort)) {
    Write-Warning "No Redis-compatible server is listening on $RedisHost`:$RedisPort and tools/redis/redis-server.exe is missing."
}

foreach ($name in $selected) {
    if (-not $roles.Contains($name)) { Write-Warning "Unknown role '$name', skipping"; continue }
    $role = $roles[$name]

    $envParts = @(
        "`$env:SQLITE_PATH='$SqlitePath'",
        "`$env:REDIS_HOST='$RedisHost'",
        "`$env:REDIS_PORT='$RedisPort'"
    )
    if ($role.ContainsKey("Env")) {
        foreach ($k in $role.Env.Keys) { $envParts += "`$env:$k='$($role.Env[$k])'" }
    }

    $jvm = @("-Xms64M", "-Xmx$($role.Xmx)", "-XX:+UseG1GC", "-XX:+ExitOnOutOfMemoryError", "--enable-native-access=ALL-UNNAMED")
    if ($role.Kind -eq "velocity") {
        $run = "& 'java' $($jvm -join ' ') -jar '$($role.Jar)'"
    } else {
        $run = "& 'java' $($jvm -join ' ') -cp 'jars/JustEnoughHypixelServer.jar' fun.ascent.server.Bootstrap $($role.Role)"
    }
    $log = Join-Path $root "logs/$name.log"
    $cmd = ($envParts -join "; ") + "; " + $run + " *> '$log'"

    $proc = Start-Process -FilePath "powershell.exe" -ArgumentList "-NoProfile", "-Command", $cmd -WorkingDirectory $root -PassThru -WindowStyle Hidden
    $started += [pscustomobject]@{ Role = $name; Pid = $proc.Id; Log = $log }
    Write-Host ("started {0,-12} pid {1} xmx {2}" -f $name, $proc.Id, $role.Xmx)
    Start-Sleep -Milliseconds 600
}

$started | ConvertTo-Json | Set-Content $pidFile
Write-Host "`nLogs in $root\logs. Stop with: .\scripts\start-all.ps1 -Stop"
Write-Host "Make sure a local Redis-compatible server is running on $RedisHost`:$RedisPort."
