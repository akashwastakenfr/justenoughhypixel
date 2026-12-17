#Requires -Version 5.1
param(
    [string]$PhoneHost = "100.101.143.113",
    [int]$Port = 8022,
    [string]$KeyPath = "$env:USERPROFILE\.ssh\phone_ed25519",
    [int]$Tail = 300
)

$ErrorActionPreference = "Stop"
$target = "admin@${PhoneHost}"
$sshArgs = @(
    "-i", $KeyPath, "-p", "$Port",
    "-o", "BatchMode=yes",
    "-o", "StrictHostKeyChecking=no",
    "-o", "UserKnownHostsFile=$env:USERPROFILE\.ssh\known_hosts_phone",
    "-o", "ConnectTimeout=15"
)

$remote = @'
RUNTIME="$HOME/AscentRuntime"
TAIL=__TAIL__
for name in proxy lobby skyblock island dungeon-hub dungeon redis; do
  echo "===ROLE $name==="
  f="$RUNTIME/logs/$name.log"
  if [ ! -f "$f" ]; then
    echo "MISSING $f"
    continue
  fi
  hits="$(tail -n "$TAIL" "$f" 2>/dev/null | grep -E 'FATAL|ERROR|Exception|Caused by:|WARN|\[Ping\] (Failed|Started)|Listening|ready' | tail -n 8 || true)"
  if [ -n "$hits" ]; then
    echo "$hits"
  else
    echo "OK no recent errors; last: $(tail -n 1 "$f" 2>/dev/null)"
  fi
done
'@
$remote = $remote.Replace("__TAIL__", "$Tail")

$output = & ssh @sshArgs $target $remote
if ($LASTEXITCODE -ne 0) { throw "ssh failed (exit $LASTEXITCODE)" }

$roles = [ordered]@{}
$current = $null
foreach ($raw in @($output)) {
    $line = ([string]$raw).TrimEnd("`r")
    if ($line -match '^===ROLE (.+)===$') {
        $current = $Matches[1]
        $roles[$current] = New-Object System.Collections.ArrayList
    } elseif ($null -ne $current -and $line.Trim().Length -gt 0) {
        [void]$roles[$current].Add($line)
    }
}

$fatal = 0; $err = 0; $warn = 0; $info = 0
$rank = @{ FATAL = 0; ERROR = 1; WARN = 2; INFO = 3 }
foreach ($role in $roles.Keys) {
    Write-Host ""
    Write-Host ("== {0} ==" -f $role) -ForegroundColor White
    $entries = @()
    foreach ($line in $roles[$role]) {
        if ($line -cmatch 'FATAL') { $sev = "FATAL"; $color = "Red"; $fatal++ }
        elseif ($line -cmatch 'ERROR|Exception|Caused by:') { $sev = "ERROR"; $color = "Red"; $err++ }
        elseif ($line -cmatch 'WARN|\[Ping\] Failed|^MISSING') { $sev = "WARN"; $color = "Yellow"; $warn++ }
        else { $sev = "INFO"; $color = "Gray"; $info++ }
        $entries += [pscustomobject]@{ Sev = $sev; Color = $color; Line = $line }
    }
    if ($entries.Count -eq 0) {
        Write-Host "  (empty)" -ForegroundColor DarkGray
        continue
    }
    foreach ($e in ($entries | Sort-Object { $rank[$_.Sev] })) {
        Write-Host ("  [{0}] {1}" -f $e.Sev, $e.Line) -ForegroundColor $e.Color
    }
}

Write-Host ""
Write-Host ("Summary: FATAL={0} ERROR={1} WARN={2} INFO={3}" -f $fatal, $err, $warn, $info) -ForegroundColor Cyan
exit 0
