$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$itemPath = Join-Path $projectRoot 'src/main/java/com/uniye/mysticartifacts/item/impl/HeavyAxeItem.java'
$eventPath = Join-Path $projectRoot 'src/main/java/com/uniye/mysticartifacts/event/HeavyAxeEvents.java'
$logicPath = Join-Path $projectRoot 'src/main/java/com/uniye/mysticartifacts/item/impl/HeavyAxeFallLogic.java'
$itemText = Get-Content -Raw $itemPath
$eventText = Get-Content -Raw $eventPath
$logicText = Get-Content -Raw $logicPath

if ($itemText -match 'getPersistentData\(\)') {
    throw 'HeavyAxeItem must not manage fall state directly'
}
if ($itemText -notmatch 'HeavyAxeEvents\.markLaunched\(target, serverLevel\)') {
    throw 'HeavyAxeItem must mark the target only through HeavyAxeEvents after applying launch velocity'
}

if ($eventText -notmatch 'LivingFallEvent' -or $eventText -notmatch 'event\.setDistance\(distance\)') {
    throw 'LivingFallEvent must raise the equivalent fall distance'
}
if ($eventText -notmatch 'event\.setDamageMultiplier\(multiplier\)') {
    throw 'LivingFallEvent must apply the configured fall multiplier'
}
if ($eventText -notmatch 'EntityTypeTags\.FALL_DAMAGE_IMMUNE') {
    throw 'Fall-immune creatures must be detected for the direct landing fallback'
}
if ($eventText -notmatch 'LivingEvent\.LivingTickEvent') {
    throw 'A server landing tick fallback must exist for creatures without LivingFallEvent'
}
if ($eventText -notmatch 'TAG_FALL_AIRBORNE' -or $eventText -notmatch 'TAG_FALL_MAX_Y') {
    throw 'Fall state must require actual airborne movement and track fall height'
}
if ($eventText -notmatch 'entity\.invulnerableTime = 0;') {
    throw 'Short-fall invulnerability frames must be cleared before fall damage'
}
if ($eventText -notmatch 'getAbilities\(\)\.invulnerable' -or $eventText -notmatch 'isSpectator\(\)') {
    throw 'Creative and spectator invulnerability must be respected'
}
if ($eventText -notmatch 'data\.remove\(TAG_FALL_AMP_UNTIL\)' -or
    $eventText -notmatch 'data\.remove\(TAG_FALL_AIRBORNE\)' -or
    $eventText -notmatch 'data\.remove\(TAG_FALL_MAX_Y\)') {
    throw 'All fall state tags must be cleared to avoid duplicated damage or residue'
}
if ($logicText -notmatch 'boostedDistance' -or $logicText -notmatch 'fallDamage') {
    throw 'Pure fall logic helpers are missing'
}

Write-Output 'Heavy Axe fall contract passed.'
