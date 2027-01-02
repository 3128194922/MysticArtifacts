$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$itemPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/item/impl/MuramasaItem.java'
$itemText = Get-Content -Raw $itemPath

if ($itemText -match 'CLOSED_KNOCKBACK_STRENGTH' -or
    $itemText -match 'target\.knockback\s*\(\s*CLOSED_KNOCKBACK_STRENGTH') {
    throw '普通形态仍在应用额外强击退'
}

if ($itemText -match 'KatanaState\.addEnergy' -or $itemText -match 'hurtEnemy') {
    throw '普通形态不应再通过命中恢复能量，能量仅由主手治疗恢复'
}

Write-Output 'katana ordinary knockback contract: PASS'
