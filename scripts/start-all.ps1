#Requires -Version 5.1
<#
    JustEnoughHypixel - local process launcher (no Docker).
    Build artifacts come from the GitHub release bundle; this script only runs them.

    Usage:
      .\scripts\start-all.ps1            start every role in the current runtime folder
      .\scripts\start-all.ps1 -Stop      stop processes started by this script
      .\scripts\start-all.ps1 -Only proxy,lobby,skyblock,island,dungeon-hub,dungeon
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
            foreach ($procId in $_.Pid) {
                try { Stop-Process -Id $procId -Force -ErrorAction SilentlyContinue } catch {}
            }
        }
        Remove-Item $pidFile -Force
    }
    Write-Host "Stopped JustEnoughHypixel processes."
    exit 0
}

if (-not (Test-Path (Join-Path $root "jars"))) {
    Write-Error "jars/ not found. Extract the GitHub Actions runtime bundle here first."
}

New-Item -ItemType Directory -Force -Path (Split-Path -Parent (Join-Path $root $SqlitePath)) | Out-Null
New-Item -ItemType Directory -Force -Path (Join-Path $root "logs"), (Join-Path $root "data") | Out-Null

# Shared Velocity forwarding secret (generated locally, never committed)
$secretFile = Join-Path $root "forwarding.secret"
if (-not (Test-Path $secretFile)) {
    $bytes = New-Object byte[] 24
    [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    [Convert]::ToBase64String($bytes) | Set-Content -NoNewline -Encoding ASCII $secretFile
    Write-Host "Generated forwarding.secret"
}

$env:SQLITE_PATH = $SqlitePath
$env:REDIS_HOST = $RedisHost
$env:REDIS_PORT = "$RedisPort"

$roles = [ordered]@{
    "proxy"       = @{ Jar = "velocity.jar"; Dir = $root; Xmx = "384M" }
    "lobby"       = @{ Jar = "jars/CoreLobby.jar"; Dir = $root; Xmx = "320M"; Port = 25567; Env = @{ ASCENT_SERVER_NAME = "lobby-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25567" } }
    "skyblock"    = @{ Jar = "jars/SkyblockHub.jar"; Dir = $root; Xmx = "640M"; Port = 25566; Env = @{ ASCENT_SERVER_NAME = "skyblock-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25566"; ASCENT_SERVER_TYPE = "HUB" } }
    "island"      = @{ Jar = "jars/SkyblockIsland.jar"; Dir = $root; Xmx = "1280M"; Port = 25568; Env = @{ ASCENT_SERVER_NAME = "island-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25568"; ASCENT_SERVER_TYPE = "ISLAND" } }
    "dungeon-hub" = @{ Jar = "jars/DungeonHub.jar"; Dir = $root; Xmx = "384M"; Port = 25569; Env = @{ ASCENT_SERVER_NAME = "dungeon-hub-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25569"; ASCENT_SERVER_TYPE = "DUNGEON_HUB" } }
    "dungeon"     = @{ Jar = "jars/SkyblockDungeon.jar"; Dir = $root; Xmx = "512M"; Port = 25570; Env = @{ ASCENT_SERVER_NAME = "dungeon-1"; ASCENT_ADVERTISE_HOST = "127.0.0.1"; ASCENT_SERVER_PORT = "25570"; ASCENT_SERVER_TYPE = "DUNGEON" } }
    "friends"     = @{ Jar = "jars/FriendService.jar"; Dir = $root; Xmx = "192M" }
    "party"       = @{ Jar = "jars/PartyService.jar"; Dir = $root; Xmx = "192M" }
}

if ($Only.Count -eq 0) {
    $selected = @("proxy", "lobby", "skyblock", "island", "dungeon-hub", "dungeon", "friends", "party")
} else {
    $selected = $Only
}

$started = @()
foreach ($name in $selected) {
    if (-not $roles.Contains($name)) { Write-Warning "Unknown role '$name', skipping"; continue }
    $role = $roles[$name]
    $java = "java"
    $args = @("-Xms64M", "-Xmx$($role.Xmx)", "-XX:+UseG1GC", "-XX:+ExitOnOutOfMemoryError",
              "--enable-native-access=ALL-UNNAMED", "-jar", $role.Jar)
    $out = Join-Path $root "logs/$name.out.log"
    $err = Join-Path $root "logs/$name.err.log"
    $envMap = @{}
    if ($role.ContainsKey("Env")) { $role.Env.GetEnumerator() | ForEach-Object { $envMap[$_.Key] = $_.Value } }
    $envMap["SQLITE_PATH"] = $SqlitePath
    $envMap["REDIS_HOST"] = $RedisHost
    $envMap["REDIS_PORT"] = "$RedisPort"

    $cmd = "`$env:SQLITE_PATH='$SqlitePath'; `$env:REDIS_HOST='$RedisHost'; `$env:REDIS_PORT='$RedisPort'; "
    foreach ($k in $envMap.Keys) {
        if ($k -notin @("SQLITE_PATH","REDIS_HOST","REDIS_PORT")) { $cmd += "`$env:$k='$($envMap[$k])'; " }
    }
    $quoted = $args | ForEach-Object { if ($_ -match '\s') { "'$_'" } else { $_ } }
    $cmd += "& '$java' $($quoted -join ' ') *> '$out'"
    $errCmd = "& '$java' $($quoted -join ' ') 2> '$err'"
    $proc = Start-Process -FilePath "powershell.exe" -ArgumentList "-NoProfile", "-Command", $cmd -WorkingDirectory $role.Dir -PassThru -WindowStyle Hidden
    $started += [pscustomobject]@{ Role = $name; Pid = $proc.Id; Log = $out }
    Write-Host ("started {0,-12} pid {1} xmx {2}" -f $name, $proc.Id, $role.Xmx)
    Start-Sleep -Milliseconds 600
}

$started | ConvertTo-Json | Set-Content $pidFile
Write-Host "`nLogs in $root\logs. Stop with: .\scripts\start-all.ps1 -Stop"
Write-Host "Make sure a local Redis-compatible server is running on $RedisHost`:$RedisPort."
