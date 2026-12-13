$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$eventPath = Join-Path $projectRoot 'src/main/java/com/uniye/mysticartifacts/event/LightningBottleEvents.java'
$tagPath = Join-Path $projectRoot 'src/main/resources/data/minecraft/tags/damage_type/is_lightning.json'

if (-not (Test-Path $tagPath)) {
    throw 'lightning_bottle_chain is not registered in the mod is_lightning tag'
}
$tag = Get-Content -Raw $tagPath
if ($tag -notmatch 'mysticartifacts:lightning_bottle_chain') {
    throw 'lightning_bottle_chain is missing from the mod is_lightning tag'
}

$events = Get-Content -Raw $eventPath
if ($events -notmatch 'BOTTLE_DAMAGE\s*=\s*2\.0F') {
    throw 'Lightning Bottle damage is not set to 2.0'
}
if ($events -notmatch 'applyLightningDamage\(primaryTarget, chainSource, BOTTLE_DAMAGE\)') {
    throw 'The primary target is not taking chain-typed lightning damage'
}
if ($events -notmatch 'ObfuscationReflectionHelper\.findMethod' -or $events -notmatch 'm_6475_') {
    throw 'The primary lightning damage does not call LivingEntity.actuallyHurt'
}
if ($events -notmatch 'candidate\.hurt\(chainSource, BOTTLE_DAMAGE\)') {
    throw 'Chain targets are not taking the shared lightning damage'
}
if ($events -notmatch 'target\.hurt\(fieldSource, BOTTLE_DAMAGE\)') {
    throw 'Lightning field targets are not taking the shared lightning damage'
}
Write-Output 'lightning bottle damage contract: PASS'
