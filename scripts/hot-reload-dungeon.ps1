param(
    [switch]$NoBuild,
    [string]$PhoneHost = "100.101.143.113",
    [int]$Port = 8022,
    [string]$KeyPath = "$env:USERPROFILE\.ssh\phone_ed25519"
)

$ErrorActionPreference = "Stop"
$repo = Split-Path -Parent $PSScriptRoot
Set-Location $repo

if (-not $NoBuild) {
    Write-Host "Building server shadowJar..." -ForegroundColor Cyan
    & .\gradlew.bat :server:shadowJar --console=plain
    if ($LASTEXITCODE -ne 0) { throw "Gradle build failed" }
}

$jar = Join-Path $repo "server\build\libs\JustEnoughHypixelServer.jar"
if (-not (Test-Path $jar)) { throw "Missing $jar" }
$restart = Join-Path $repo "termux\restart-role.sh"

$sshArgs = @(
    "-i", $KeyPath, "-p", "$Port",
    "-o", "BatchMode=yes",
    "-o", "StrictHostKeyChecking=no",
    "-o", "UserKnownHostsFile=$env:USERPROFILE\.ssh\known_hosts_phone",
    "-o", "ConnectTimeout=15"
)
$scpArgs = @("-i", $KeyPath, "-P", "$Port", "-o", "BatchMode=yes",
    "-o", "StrictHostKeyChecking=no",
    "-o", "UserKnownHostsFile=$env:USERPROFILE\.ssh\known_hosts_phone")
$target = "admin@${PhoneHost}"

Write-Host "Uploading server jar to phone..." -ForegroundColor Cyan
& scp @scpArgs $jar "${target}:AscentRuntime/jars/JustEnoughHypixelServer.jar.new"
if ($LASTEXITCODE -ne 0) { throw "scp jar failed" }
& scp @scpArgs $restart "${target}:justenoughhypixel/termux/restart-role.sh"
if ($LASTEXITCODE -ne 0) { throw "scp restart-role.sh failed" }

$remote = @'
set -e
mv ~/AscentRuntime/jars/JustEnoughHypixelServer.jar.new ~/AscentRuntime/jars/JustEnoughHypixelServer.jar
cd ~/justenoughhypixel
sed -i 's/\r$//' termux/restart-role.sh 2>/dev/null || true
nohup setsid bash termux/restart-role.sh dungeon > ~/AscentRuntime/logs/start-dungeon.out.log 2>&1 < /dev/null &
for i in $(seq 1 90); do
  if (exec 3<>/dev/tcp/127.0.0.1/25570) 2>/dev/null; then exec 3>&-; echo "Dungeon port 25570 ready"; exit 0; fi
  sleep 1
done
echo "Dungeon did not open port 25570 in time; last log:"
tail -n 25 ~/AscentRuntime/logs/dungeon.log 2>/dev/null || true
exit 1
'@
Write-Host "Restarting dungeon role on phone..." -ForegroundColor Cyan
& ssh @sshArgs $target $remote
if ($LASTEXITCODE -ne 0) { throw "Remote restart failed" }
Write-Host "Dungeon hot reload complete." -ForegroundColor Green
