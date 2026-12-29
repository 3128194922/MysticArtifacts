$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$itemPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/item/impl/MuramasaItem.java'
$itemText = Get-Content -Raw $itemPath

if ($itemText -match 'applyForgeHandTransform') {
    throw 'MuramasaItem still overrides Forge first-person hand transforms and can bypass the vanilla sword attack animation'
}

if ($itemText -match 'getCustomRenderer') {
    throw 'MuramasaItem must use the vanilla item renderer for first-person attacks'
}

Write-Output 'katana first-person attack contract: PASS'
