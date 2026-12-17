#Requires -Version 5.1
param(
    [switch]$SkipBuild
)

$ErrorActionPreference = "Stop"
$repo = Split-Path -Parent $PSScriptRoot
Set-Location $repo

$failed = $false
function Write-Check([string]$Name, [bool]$Ok, [string]$Detail) {
    if ($Ok) {
        Write-Host ("[PASS] {0} - {1}" -f $Name, $Detail) -ForegroundColor Green
    } else {
        Write-Host ("[FAIL] {0} - {1}" -f $Name, $Detail) -ForegroundColor Red
        $script:failed = $true
    }
}

if (-not $SkipBuild) {
    Write-Host "Building :server:shadowJar ..." -ForegroundColor Cyan
    & .\gradlew.bat :server:shadowJar --console=plain
    if ($LASTEXITCODE -ne 0) {
        Write-Host ("VERIFY: FAIL (gradle exit {0})" -f $LASTEXITCODE) -ForegroundColor Red
        exit 1
    }
    Write-Check "gradle :server:shadowJar" $true "built"
} else {
    Write-Host "[SKIP] gradle :server:shadowJar (-SkipBuild)"
}

$jar = Join-Path $repo "server\build\libs\JustEnoughHypixelServer.jar"
$jarOk = (Test-Path -LiteralPath $jar -PathType Leaf)
if ($jarOk) {
    $len = (Get-Item -LiteralPath $jar).Length
    $jarOk = ($len -gt 1MB)
    Write-Check "jar exists" $jarOk ("{0} ({1:N1} MB)" -f $jar, ($len / 1MB))
} else {
    Write-Check "jar exists" $false $jar
}

$requiredClasses = @(
    "fun/ascent/server/Bootstrap.class",
    "fun/ascent/skyblock/item/items/ItemDefinitions.class",
    "fun/ascent/skyblock/item/items/ItemCatalog.class",
    "fun/ascent/skyblock/player/SkyblockPlayer.class",
    "fun/ascent/skyblock/player/actionbar/ActionBarManager.class",
    "fun/ascent/skyblock/dungeon/DungeonInstance.class",
    "fun/ascent/skyblock/dungeon/BossArena.class",
    "fun/ascent/skyblock/dungeon/template/RoomTemplate.class"
)
if ($jarOk) {
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $missing = @()
    $zip = [System.IO.Compression.ZipFile]::OpenRead($jar)
    try {
        foreach ($cls in $requiredClasses) {
            if ($null -eq $zip.GetEntry($cls)) { $missing += $cls }
        }
    } finally {
        $zip.Dispose()
    }
    $detail = "missing: " + ($missing -join ", ")
    if ($missing.Count -eq 0) { $detail = "{0}/{0} present" -f $requiredClasses.Count }
    Write-Check "jar key classes" ($missing.Count -eq 0) $detail
} else {
    Write-Check "jar key classes" $false "skipped (no jar)"
}

$sourceChecks = @(
    @("core-skyblock\src\main\java\fun\ascent\skyblock\item\items\ItemCatalog.java", "items\.add\("),
    @("core-skyblock\src\main\java\fun\ascent\skyblock\item\items\ItemDefinitions.java", "class ItemDefinitions"),
    @("core-skyblock\src\main\java\fun\ascent\skyblock\player\SkyblockPlayer.java", "class SkyblockPlayer"),
    @("core-skyblock\src\main\java\fun\ascent\skyblock\player\actionbar\ActionBarManager.java", "refreshDisplay"),
    @("skyblock.dungeon\src\main\java\fun\ascent\skyblock\dungeon\DungeonInstance.java", "class DungeonInstance"),
    @("skyblock.dungeon\src\main\java\fun\ascent\skyblock\dungeon\BossArena.java", "class BossArena"),
    @("skyblock.dungeon\src\main\java\fun\ascent\skyblock\dungeon\template\RoomTemplate.java", "class RoomTemplate")
)
$srcMissing = @()
foreach ($pair in $sourceChecks) {
    $file = Join-Path $repo $pair[0]
    if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { $srcMissing += $pair[0]; continue }
    $hit = Select-String -LiteralPath $file -Pattern $pair[1] -Quiet
    if (-not $hit) { $srcMissing += $pair[0] }
}
$srcDetail = "missing: " + ($srcMissing -join ", ")
if ($srcMissing.Count -eq 0) { $srcDetail = "{0}/{0} present" -f $sourceChecks.Count }
Write-Check "source key classes" ($srcMissing.Count -eq 0) $srcDetail

$catalog = Join-Path $repo "core-skyblock\src\main\java\fun\ascent\skyblock\item\items\ItemCatalog.java"
$defCount = 0
if (Test-Path -LiteralPath $catalog -PathType Leaf) {
    $adds = @(Select-String -LiteralPath $catalog -Pattern "items\.add\(").Count
    $loopTiers = 0
    if (Select-String -LiteralPath $catalog -Pattern "for \(int tier = 1; tier <= 7; tier\+\+\)" -Quiet) { $loopTiers = 7 }
    $defCount = $adds
    if ($loopTiers -gt 0 -and $adds -gt 0) { $defCount = $adds - 1 + $loopTiers }
}
Write-Check "ItemDefinitions count" ($defCount -gt 0) ("{0} definitions in ItemCatalog" -f $defCount)

if ($failed) {
    Write-Host "VERIFY: FAIL" -ForegroundColor Red
    exit 1
}
Write-Host "VERIFY: PASS" -ForegroundColor Green
exit 0
