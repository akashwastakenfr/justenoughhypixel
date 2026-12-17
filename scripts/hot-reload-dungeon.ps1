#Requires -Version 5.1
# Backwards-compatible wrapper: delegates to deploy-phone.ps1 -Mode dungeon.
param(
    [switch]$NoBuild,
    [switch]$Force,
    [switch]$SkipProxy,
    [switch]$DryRun,
    [string]$PhoneHost = "100.101.143.113",
    [int]$Port = 8022,
    [string]$KeyPath = "$env:USERPROFILE\.ssh\phone_ed25519"
)

$ErrorActionPreference = "Stop"
$deploy = Join-Path $PSScriptRoot "deploy-phone.ps1"
& $deploy -Mode dungeon -NoBuild:$NoBuild -Force:$Force -SkipProxy:$SkipProxy -DryRun:$DryRun -PhoneHost $PhoneHost -Port $Port -KeyPath $KeyPath
