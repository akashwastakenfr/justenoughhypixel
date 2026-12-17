#Requires -Version 5.1
<#
.SYNOPSIS
    Fast deploy of JustEnoughHypixel to the Android/Termux phone.

.DESCRIPTION
    Everything (upload + apply + restart + wait + log summary) runs over ONE SSH
    connection: a small tar payload is streamed to stdin of `ssh ... "tar -xf - ..."`.
    SSH setup to the phone takes ~15-20s per connection, so avoiding the old
    scp-jar + scp-scripts + ssh sequence saves 2-3 handshakes per deploy.

    Modes:
      full    - build :server:shadowJar (+ :core-proxy:shadowJar unless -SkipProxy),
                send only changed jar/CoreProxy (tiny termux scripts always sent),
                stop+start all roles, wait for all ports, ping + error summary.
      dungeon - build :server:shadowJar, sync jar + termux scripts, restart only
                the dungeon role and wait for port 25570.
      hot     - fastest jar-only reload: send the server jar only if changed,
                restart the dungeon role assuming termux scripts already synced.

    Jar/CoreProxy skipping uses a local state file
    (%LOCALAPPDATA%\JustEnoughHypixel\deploy-state.json) recording what the phone
    had after the last successful deploy. The remote helper verifies remote
    sha256 anyway: if the phone jar/proxy drifted (manual change / interrupted
    deploy), it reports a mismatch without touching anything and the script
    automatically retries once with the full payload. Use -Force to always send.

.EXAMPLE
    .\scripts\deploy-phone.ps1                 # full deploy (build + sync + restart all)
    .\scripts\deploy-phone.ps1 -Mode dungeon   # rebuild + restart dungeon only
    .\scripts\deploy-phone.ps1 -Mode hot -NoBuild
    .\scripts\deploy-phone.ps1 -Mode full -DryRun   # local-only plan, no network
#>
[CmdletBinding()]
param(
    [ValidateSet("full", "dungeon", "hot")]
    [string]$Mode = "full",
    [switch]$NoBuild,
    [switch]$Force,
    [switch]$SkipProxy,
    [switch]$DryRun,
    [string]$PhoneHost = "100.101.143.113",
    [int]$Port = 8022,
    [string]$KeyPath = "$env:USERPROFILE\.ssh\phone_ed25519",
    [ValidateRange(10, 900)]
    [int]$WaitSeconds = 180
)

$ErrorActionPreference = "Stop"
$repo = Split-Path -Parent $PSScriptRoot
Set-Location $repo

# ---- Local parameter checks (fail fast, before build/network) ----
if (-not (Test-Path -LiteralPath $KeyPath -PathType Leaf)) {
    throw "SSH key not found: $KeyPath (pass -KeyPath or create the key)"
}
foreach ($exe in @("ssh", "tar")) {
    if (-not (Get-Command $exe -ErrorAction SilentlyContinue)) {
        throw "Required command '$exe' not found in PATH"
    }
}

$target = "admin@${PhoneHost}"
$jar = Join-Path $repo "server\build\libs\JustEnoughHypixelServer.jar"
$proxyJar = Join-Path $repo "core-proxy\build\libs\CoreProxy.jar"
$termuxDir = Join-Path $repo "termux"
$termuxNames = @("start.sh", "stop.sh", "restart-role.sh", "run-game-inside.sh", "status.sh")

# ---- Build (incremental; only the jars needed for this mode) ----
$syncProxy = ($Mode -eq "full" -and -not $SkipProxy)
$gradleTasks = @(":server:shadowJar")
if ($syncProxy) { $gradleTasks += ":core-proxy:shadowJar" }
if (-not $NoBuild) {
    Write-Host ("Building {0} ..." -f ($gradleTasks -join " ")) -ForegroundColor Cyan
    & .\gradlew.bat @gradleTasks --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Gradle build failed ($LASTEXITCODE)" }
}

if (-not (Test-Path -LiteralPath $jar -PathType Leaf)) { throw "Missing $jar" }

# CoreProxy is only synced in full mode, and only when the local jar is fresh
# (built now, or newer than all proxy-related sources when -NoBuild is used).
if ($syncProxy) {
    if (-not (Test-Path -LiteralPath $proxyJar -PathType Leaf)) {
        Write-Host "CoreProxy.jar missing; skipping proxy sync (pass -SkipProxy to silence)." -ForegroundColor Yellow
        $syncProxy = $false
    } elseif ($NoBuild) {
        $proxyDeps = @("core-proxy", "commons", "discord-sync", "service.friend", "service.party")
        $newestSrc = $proxyDeps |
            ForEach-Object { Join-Path $repo "$_\src" } |
            Where-Object { Test-Path -LiteralPath $_ } |
            ForEach-Object { Get-ChildItem -LiteralPath $_ -Recurse -File -ErrorAction SilentlyContinue } |
            Sort-Object LastWriteTime -Descending |
            Select-Object -First 1
        if ($null -ne $newestSrc -and (Get-Item -LiteralPath $proxyJar).LastWriteTime -lt $newestSrc.LastWriteTime) {
            Write-Host "CoreProxy.jar is older than its sources; skipping stale proxy sync under -NoBuild." -ForegroundColor Yellow
            $syncProxy = $false
        }
    }
}

function Get-Sha256([string]$Path) {
    return (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash.ToLowerInvariant()
}

$localJarHash = Get-Sha256 $jar
$localProxyHash = $null
if ($syncProxy) { $localProxyHash = Get-Sha256 $proxyJar }

# ---- Local deploy state (what the phone had after the last success) ----
$stateDir = Join-Path $env:LOCALAPPDATA "JustEnoughHypixel"
$stateFile = Join-Path $stateDir "deploy-state.json"
$state = $null
if (Test-Path -LiteralPath $stateFile -PathType Leaf) {
    try { $state = Get-Content -LiteralPath $stateFile -Raw | ConvertFrom-Json } catch { $state = $null }
}
$stateJar = $null
$stateProxy = $null
if ($null -ne $state -and ([string]$state.phone) -eq $PhoneHost -and ([string]$state.port) -eq "$Port") {
    $stateJar = [string]$state.jar
    $stateProxy = [string]$state.proxy
}

$sendJar = ($Force -or ($localJarHash -ne $stateJar))
$sendProxy = ($syncProxy -and ($Force -or ($localProxyHash -ne $stateProxy)))

if ($DryRun) {
    $plan = @()
    $plan += ("jar: " + $(if ($sendJar) { "send (local hash differs from last deployed state)" } else { "skip (unchanged since last deploy)" }))
    if ($syncProxy) { $plan += ("CoreProxy: " + $(if ($sendProxy) { "send" } else { "skip (unchanged)" })) }
    elseif ($Mode -eq "full") { $plan += "CoreProxy: skip (-SkipProxy or jar not fresh)" }
    if ($Mode -ne "hot") { $plan += "termux scripts: send (tiny, ~15 KB)" }
    $action = if ($Mode -eq "full") { "restart all roles" } else { "restart dungeon" }
    Write-Host ("[DryRun] mode={0} target={1}:{2}; would {3}; remote action: {4}" -f $Mode, $PhoneHost, $Port, ($plan -join "; "), $action) -ForegroundColor Yellow
    Write-Host ("[DryRun] State file: {0}" -f $stateFile) -ForegroundColor DarkGray
    exit 0
}

# ---- Single-connection remote helper (runs on the phone after tar extract) ----
$runTemplate = @'
#!/data/data/com.termux/files/usr/bin/bash
# Generated by scripts/deploy-phone.ps1 - runs on the phone from ~/.deploy-stage.
set -u
STAGE="$HOME/.deploy-stage"
RUNTIME="$HOME/AscentRuntime"
TR="$HOME/justenoughhypixel/termux"
JAR="$RUNTIME/jars/JustEnoughHypixelServer.jar"
PROXY="$RUNTIME/plugins/CoreProxy.jar"
SENT_JAR=__SENT_JAR__
EXPECT_JAR="__EXPECT_JAR__"
SENT_PROXY=__SENT_PROXY__
EXPECT_PROXY="__EXPECT_PROXY__"
trap 'rm -rf "$STAGE" 2>/dev/null || true' EXIT
sha() { sha256sum "$1" 2>/dev/null | cut -d' ' -f1; }
mkdir -p "$RUNTIME/logs" "$RUNTIME/jars" "$RUNTIME/plugins" "$HOME/justenoughhypixel"

if [ "$SENT_JAR" = "1" ]; then
  NEW_JAR="$STAGE/AscentRuntime/jars/JustEnoughHypixelServer.jar"
  [ -f "$NEW_JAR" ] || { echo "PAYLOAD_MISSING:jar"; exit 11; }
  got="$(sha "$NEW_JAR")"
  [ "$got" = "$EXPECT_JAR" ] || { echo "STAGE_HASH_MISMATCH:jar ($got)"; exit 11; }
  mv -f "$NEW_JAR" "$JAR" || exit 11
  echo "JAR_APPLIED"
else
  got="$(sha "$JAR")"
  if [ "$got" != "$EXPECT_JAR" ]; then
    echo "MISMATCH:jar remote=$got expected=$EXPECT_JAR"
    exit 3
  fi
  echo "JAR_UNCHANGED"
fi

if [ "$EXPECT_PROXY" != "-" ]; then
  if [ "$SENT_PROXY" = "1" ]; then
    NEW_PROXY="$STAGE/AscentRuntime/plugins/CoreProxy.jar"
    [ -f "$NEW_PROXY" ] || { echo "PAYLOAD_MISSING:proxy"; exit 11; }
    got="$(sha "$NEW_PROXY")"
    [ "$got" = "$EXPECT_PROXY" ] || { echo "STAGE_HASH_MISMATCH:proxy ($got)"; exit 11; }
    mv -f "$NEW_PROXY" "$PROXY" || exit 11
    echo "PROXY_APPLIED"
  else
    got="$(sha "$PROXY")"
    if [ "$got" != "$EXPECT_PROXY" ]; then
      echo "MISMATCH:proxy remote=$got expected=$EXPECT_PROXY"
      exit 3
    fi
    echo "PROXY_UNCHANGED"
  fi
fi

if [ -d "$STAGE/justenoughhypixel/termux" ]; then
  mkdir -p "$TR"
  for f in start.sh stop.sh restart-role.sh run-game-inside.sh status.sh; do
    if [ -f "$STAGE/justenoughhypixel/termux/$f" ]; then
      sed -i 's/\r$//' "$STAGE/justenoughhypixel/termux/$f" 2>/dev/null || true
      chmod +x "$STAGE/justenoughhypixel/termux/$f" 2>/dev/null || true
      cp "$STAGE/justenoughhypixel/termux/$f" "$TR/$f" || exit 11
    fi
  done
fi
[ -f "$TR/restart-role.sh" ] || { echo "MISSING_REMOTE_SCRIPT:$TR/restart-role.sh (run -Mode dungeon once)"; exit 11; }
__MODE_BODY__
'@

$fullBody = @'
echo "Stopping old processes..."
bash "$TR/stop.sh" > "$RUNTIME/logs/deploy-stop.out.log" 2>&1 || true
echo "Starting all roles..."
nohup setsid bash "$TR/start.sh" > "$RUNTIME/logs/deploy-start.out.log" 2>&1 < /dev/null &
WAIT=__WAIT__
port_log() {
  case "$1" in
    6379) echo redis ;; 25565) echo proxy ;; 25566) echo skyblock ;; 25567) echo lobby ;;
    25568) echo island ;; 25569) echo dungeon-hub ;; 25570) echo dungeon ;; *) echo unknown ;;
  esac
}
PORTS="6379 25565 25566 25567 25568 25569 25570"
deadline=$(( $(date +%s) + WAIT ))
missing=""
while :; do
  missing=""
  for p in $PORTS; do
    if ! (exec 3<>/dev/tcp/127.0.0.1/$p) 2>/dev/null; then
      missing="$missing $p"
    fi
  done
  [ -z "$missing" ] && break
  if grep -q '^ERROR:' "$RUNTIME/logs/deploy-start.out.log" 2>/dev/null; then
    echo "START_FAILED"
    tail -n 30 "$RUNTIME/logs/deploy-start.out.log" 2>/dev/null || true
    exit 2
  fi
  [ "$(date +%s)" -ge "$deadline" ] && break
  sleep 0.25
done
if [ -n "$missing" ]; then
  echo "PORTS_FAIL:$missing"
  tail -n 20 "$RUNTIME/logs/deploy-start.out.log" 2>/dev/null || true
  for p in $missing; do
    name="$(port_log "$p")"
    f="$RUNTIME/logs/$name.log"
    if [ -f "$f" ]; then
      echo "--- $name ($p) last 15 lines ---"
      tail -n 15 "$f" 2>/dev/null || true
    fi
  done
  exit 2
fi
echo "PORTS_OK: 6379 25565 25566 25567 25568 25569 25570"
sleep 1
if command -v redis-cli >/dev/null 2>&1; then
  echo "REDIS_PING: $(redis-cli -h 127.0.0.1 -p 6379 ping 2>&1 | tr -d '\r')"
  i=0
  keys=""
  while [ $i -lt 16 ]; do
    keys="$(redis-cli -h 127.0.0.1 -p 6379 --raw keys 'ascent:servers:*' 2>/dev/null | tr '\n' ' ')"
    [ -n "$keys" ] && break
    sleep 0.5
    i=$((i+1))
  done
  echo "SERVER_PINGS: $keys"
else
  echo "REDIS_PING: redis-cli unavailable"
  grep -h "\[Ping\]" "$RUNTIME"/logs/*.log 2>/dev/null | tail -n 10 | sed 's/^/PING_LOG: /' || true
fi
grep -h "\[Ping\] Failed" "$RUNTIME"/logs/*.log 2>/dev/null | tail -n 5 | sed 's/^/PING_FAIL: /' || true
echo "--- recent ERROR/Exception (last 300 lines per role log) ---"
for name in proxy lobby skyblock island dungeon-hub dungeon redis; do
  f="$RUNTIME/logs/$name.log"
  [ -f "$f" ] || continue
  hits="$(tail -n 300 "$f" 2>/dev/null | grep -E 'FATAL|ERROR|Exception|Caused by:' | tail -n 5 || true)"
  if [ -n "$hits" ]; then
    echo "## $name"
    echo "$hits"
  fi
done
echo "--- done ---"
'@

$dungeonBody = @'
nohup setsid bash "$TR/restart-role.sh" dungeon > "$RUNTIME/logs/start-dungeon.out.log" 2>&1 < /dev/null &
deadline=$(( $(date +%s) + 90 ))
while :; do
  if (exec 3<>/dev/tcp/127.0.0.1/25570) 2>/dev/null; then
    echo "Dungeon port 25570 ready"
    break
  fi
  if grep -q '^ERROR:' "$RUNTIME/logs/start-dungeon.out.log" 2>/dev/null; then
    echo "Restart failed:"
    tail -n 30 "$RUNTIME/logs/start-dungeon.out.log" 2>/dev/null || true
    exit 1
  fi
  if [ "$(date +%s)" -ge "$deadline" ]; then
    echo "Dungeon did not open port 25570 in time; last log:"
    tail -n 30 "$RUNTIME/logs/dungeon.log" 2>/dev/null || true
    tail -n 20 "$RUNTIME/logs/start-dungeon.out.log" 2>/dev/null || true
    exit 1
  fi
  sleep 0.25
done
sleep 1
tail -n 120 "$RUNTIME/logs/dungeon.log" 2>/dev/null | grep -E 'FATAL|ERROR|Exception|Caused by:' | tail -n 5 || true
'@

function Quote-Arg([string]$Value) {
    if ($Value -match '[\s"]') { return '"' + $Value.Replace('"', '\"') + '"' }
    return $Value
}

function Invoke-PhoneDeploy {
    param([bool]$SendJar, [bool]$SendProxy)

    $work = Join-Path ([System.IO.Path]::GetTempPath()) ("jeh-deploy-" + [guid]::NewGuid().ToString("N"))
    $stage = Join-Path $work "stage"
    $tarPath = Join-Path $work "payload.tar"
    $outFile = Join-Path $work "stdout.txt"
    $errFile = Join-Path $work "stderr.txt"
    try {
        [void](New-Item -ItemType Directory -Force -Path (Join-Path $stage ".deploy"))

        if ($SendJar) {
            $dstJar = Join-Path $stage "AscentRuntime\jars\JustEnoughHypixelServer.jar"
            [void](New-Item -ItemType Directory -Force -Path (Split-Path -Parent $dstJar))
            try { [void](New-Item -ItemType HardLink -Path $dstJar -Target $jar -ErrorAction Stop) }
            catch { Copy-Item -LiteralPath $jar -Destination $dstJar -Force }
        }
        if ($SendProxy) {
            $dstProxy = Join-Path $stage "AscentRuntime\plugins\CoreProxy.jar"
            [void](New-Item -ItemType Directory -Force -Path (Split-Path -Parent $dstProxy))
            try { [void](New-Item -ItemType HardLink -Path $dstProxy -Target $proxyJar -ErrorAction Stop) }
            catch { Copy-Item -LiteralPath $proxyJar -Destination $dstProxy -Force }
        }
        if ($Mode -ne "hot") {
            $dstTermux = Join-Path $stage "justenoughhypixel\termux"
            [void](New-Item -ItemType Directory -Force -Path $dstTermux)
            foreach ($name in $termuxNames) {
                $src = Join-Path $termuxDir $name
                if (-not (Test-Path -LiteralPath $src -PathType Leaf)) { throw "Missing $src" }
                Copy-Item -LiteralPath $src -Destination (Join-Path $dstTermux $name) -Force
            }
        }

        $expectProxy = if ($syncProxy) { $localProxyHash } else { "-" }
        $body = if ($Mode -eq "full") { $fullBody.Replace("__WAIT__", "$WaitSeconds") } else { $dungeonBody }
        $runScript = $runTemplate.Replace("__SENT_JAR__", $(if ($SendJar) { "1" } else { "0" }))
        $runScript = $runScript.Replace("__EXPECT_JAR__", $localJarHash)
        $runScript = $runScript.Replace("__SENT_PROXY__", $(if ($SendProxy) { "1" } else { "0" }))
        $runScript = $runScript.Replace("__EXPECT_PROXY__", [string]$expectProxy)
        $runScript = $runScript.Replace("__MODE_BODY__", $body)
        # Normalize to LF so the phone's bash never sees CR.
        $runScript = $runScript.Replace("`r`n", "`n").Replace("`r", "`n")
        $runPath = Join-Path $stage ".deploy\run.sh"
        [System.IO.File]::WriteAllText($runPath, $runScript, (New-Object System.Text.UTF8Encoding($false)))

        & tar.exe -cf $tarPath -C $stage . | Out-Null
        if ($LASTEXITCODE -ne 0) { throw "tar payload creation failed ($LASTEXITCODE)" }

        $knownHosts = Join-Path $env:USERPROFILE ".ssh\known_hosts_phone"
        $remoteCmd = 'rm -rf $HOME/.deploy-stage && mkdir -p $HOME/.deploy-stage && tar -xf - -C $HOME/.deploy-stage && bash $HOME/.deploy-stage/.deploy/run.sh'
        $spArgs = @(
            "-T",
            "-i", (Quote-Arg $KeyPath),
            "-p", "$Port",
            "-o", "BatchMode=yes",
            "-o", "StrictHostKeyChecking=no",
            "-o", (Quote-Arg "UserKnownHostsFile=$knownHosts"),
            "-o", "ConnectTimeout=10",
            "-o", "ServerAliveInterval=15",
            "-o", "ServerAliveCountMax=4",
            $target,
            (Quote-Arg $remoteCmd)
        )
        $sshExe = (Get-Command ssh).Source
        $proc = Start-Process -FilePath $sshExe -ArgumentList $spArgs -NoNewWindow -Wait -PassThru `
            -RedirectStandardInput $tarPath -RedirectStandardOutput $outFile -RedirectStandardError $errFile
        $code = $proc.ExitCode

        $lines = @()
        if (Test-Path -LiteralPath $outFile) { $lines += @(Get-Content -LiteralPath $outFile -Encoding UTF8) }
        if (Test-Path -LiteralPath $errFile) {
            $errLines = @(Get-Content -LiteralPath $errFile -Encoding UTF8 | Where-Object { $_.Trim().Length -gt 0 })
            if ($errLines.Count -gt 0) { $lines += $errLines }
        }
        return [pscustomobject]@{ Code = $code; Lines = $lines }
    } finally {
        Remove-Item -LiteralPath $work -Recurse -Force -ErrorAction SilentlyContinue
    }
}

function Show-Lines($Lines) {
    foreach ($line in @($Lines)) {
        if ($line -match '^(MISMATCH|PAYLOAD_MISSING|MISSING_REMOTE_SCRIPT|STAGE_HASH_MISMATCH)') {
            Write-Host $line -ForegroundColor Red
        } elseif ($line -match '^(PORTS_FAIL|START_FAILED|Restart failed|Dungeon did not)') {
            Write-Host $line -ForegroundColor Red
        } else {
            Write-Host $line
        }
    }
}

$summary = @()
if ($sendJar) { $summary += "jar" }
if ($sendProxy) { $summary += "CoreProxy.jar" }
if ($Mode -ne "hot") { $summary += "termux scripts" }
$uploadDesc = if ($summary.Count -gt 0) { $summary -join ", " } else { "nothing (jar already current)" }
Write-Host ("Deploying mode={0} to {1} ({2}) ..." -f $Mode, $target, $uploadDesc) -ForegroundColor Cyan

$result = Invoke-PhoneDeploy -SendJar $sendJar -SendProxy $sendProxy
if ($result.Code -eq 3) {
    Write-Host "Phone jar/proxy hash differs from local state; retrying once with full upload ..." -ForegroundColor Yellow
    Show-Lines $result.Lines
    $result = Invoke-PhoneDeploy -SendJar $true -SendProxy $syncProxy
}
Show-Lines $result.Lines
if ($result.Code -ne 0) {
    throw ("Remote deploy failed (exit {0})" -f $result.Code)
}

# ---- Persist state only after a successful deploy ----
$proxyState = if ($syncProxy) { $localProxyHash } elseif ($stateProxy) { $stateProxy } else { $null }
$newState = [ordered]@{
    phone     = $PhoneHost
    port      = $Port
    jar       = $localJarHash
    proxy     = $proxyState
    updatedAt = (Get-Date).ToString("o")
}
[void](New-Item -ItemType Directory -Force -Path $stateDir)
$newState | ConvertTo-Json | Set-Content -LiteralPath $stateFile -Encoding UTF8

Write-Host ("Deploy {0} complete." -f $Mode) -ForegroundColor Green
