$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$itemPath = Join-Path $projectRoot 'src/main/java/com/uniye/mysticartifacts/item/impl/HeavyAxeItem.java'
$eventPath = Join-Path $projectRoot 'src/main/java/com/uniye/mysticartifacts/event/HeavyAxeEvents.java'
$logicPath = Join-Path $projectRoot 'src/main/java/com/uniye/mysticartifacts/item/impl/HeavyAxeFallLogic.java'
$testSourcePath = Join-Path $projectRoot 'src/test/java/com/uniye/mysticartifacts/item/impl/HeavyAxeFallLogicTest.java'
$itemText = Get-Content -Raw $itemPath
$eventText = Get-Content -Raw $eventPath
$logicText = Get-Content -Raw $logicPath

function Assert-Contains([string]$text, [string]$pattern, [string]$message) {
    if ($text -notmatch $pattern) {
        throw $message
    }
}

function Assert-Omits([string]$text, [string]$pattern, [string]$message) {
    if ($text -match $pattern) {
        throw $message
    }
}

# ---- 物品：击飞与标记保持不变 ----
Assert-Omits $itemText 'getPersistentData\(\)' 'HeavyAxeItem must not manage fall state directly'
Assert-Contains $itemText 'HeavyAxeEvents\.markLaunched\(target, serverLevel\)' 'HeavyAxeItem must mark the target only through HeavyAxeEvents after applying launch velocity'
Assert-Contains $itemText 'Config\.HeavyAxeLaunchHorizontal' 'HeavyAxeItem must keep the horizontal launch for every target including fall-immune ones'
Assert-Contains $itemText 'Config\.HeavyAxeLaunchVertical' 'HeavyAxeItem must keep the vertical launch for every target including fall-immune ones'
Assert-Contains $itemText 'return super\.hurtEnemy\(stack, target, attacker\);' 'HeavyAxeItem must keep normal melee attack damage'

# ---- 不再依赖原版 fall 伤害结算 ----
Assert-Omits $eventText 'setDistance\(' 'Heavy axe must not rely on event.setDistance to amplify vanilla fall damage'
Assert-Omits $eventText 'setDamageMultiplier\(' 'Heavy axe must not rely on event.setDamageMultiplier to amplify vanilla fall damage'
Assert-Omits $eventText 'damageSources\(\)\.fall\(\)|DamageTypes\.FALL' 'Heavy axe impact damage must not use the fall damage source'
Assert-Omits $eventText 'MobEffects\.JUMP' 'Jump boost must not be special-cased'

# ---- generic() 主动结算 + 直接扣血兜底 ----
Assert-Contains $eventText 'damageSources\(\)\.generic\(\)' 'Impact damage must be settled with generic() damage'
Assert-Contains $eventText 'entity\.hurt\(source, \(float\) damage\)' 'Impact damage must be applied through hurt()'
Assert-Contains $eventText 'entity\.invulnerableTime = 0;' 'Hit invulnerability frames must be cleared before impact damage'
Assert-Contains $eventText 'HeavyAxeFallLogic\.needsHealthFallback\(' 'Fallback must require generic damage to have had no effect'
Assert-Contains $eventText 'HeavyAxeFallLogic\.fallbackHealth\(' 'Fallback health must go through the tested pure helper'
Assert-Contains $eventText 'entity\.setHealth\(' 'Fallback must deduct health directly when hurt had no effect'
Assert-Contains $eventText 'getAbsorptionAmount\(\)' 'Absorbed damage must be detected so fallback never double-deducts'
Assert-Contains $eventText 'isDeadOrDying\(\)' 'Fallback must handle the death flow when health reaches zero'
Assert-Contains $eventText 'entity\.die\(source\)' 'Fallback death must run the normal death flow'
Assert-Contains $eventText 'isInvulnerableTo\(source\)' 'Invulnerable targets must not be damaged'
Assert-Contains $eventText 'getAbilities\(\)\.invulnerable' 'Creative invulnerability must be respected'
Assert-Contains $eventText 'isSpectator\(\)' 'Spectator invulnerability must be respected'
Assert-Contains $eventText 'LivingAttackEvent' 'Other mods cancelling LivingAttackEvent must be observed'
Assert-Contains $eventText 'LivingHurtEvent' 'Other mods cancelling LivingHurtEvent must be observed'
Assert-Contains $eventText 'probe\.canceled' 'Cancelled damage events must suppress the direct-health fallback'

# ---- 统一撞地结算入口，LivingFallEvent 与 LivingTickEvent 共用，一次击飞最多一次 ----
Assert-Contains $eventText 'private static void settleImpact\(' 'LivingFallEvent and tick must share one settlement entry'
Assert-Contains $eventText 'TAG_FALL_SETTLED' 'Settlement completion flag must prevent double settlement'
Assert-Contains $eventText 'data\.getBoolean\(TAG_FALL_SETTLED\)' 'Already settled targets must not settle again'
Assert-Contains $eventText 'event\.setCanceled\(true\)' 'Valid heavy axe fall events must suppress the same vanilla fall damage'
Assert-Contains $eventText 'LivingFallEvent' 'LivingFallEvent must trigger the shared settlement entry'
Assert-Contains $eventText 'LivingEvent\.LivingTickEvent' 'LivingTickEvent fallback must be restored'
Assert-Contains $eventText 'settleImpact\(entity, event\.getDistance\(\),\s*event\.getDamageMultiplier\(\),\s*"fall_event"\)' 'LivingFallEvent must settle with its actual distance and event multiplier'
Assert-Contains $eventText 'settleImpact\(entity, actualDistance,\s*1\.0F,\s*"tick_fallback"\)' 'Tick fallback must settle with its recorded actual fall distance'
Assert-Contains $eventText 'HeavyAxeFallLogic\.boostedDistance\(\s*safeDistance,\s*Config\.HeavyAxeFallDistanceBonus\)' 'Fall distance bonus must be added to the actual fall distance'
Assert-Contains $eventText 'HeavyAxeFallLogic\.multipliedMultiplier\(\s*baseMultiplier,\s*Config\.HeavyAxeFallDamageMultiplier\)' 'Configured multiplier must compose with the event multiplier'
Assert-Contains $eventText 'HeavyAxeFallLogic\.fallDamage\(distance, multiplier\)' 'Shared settlement must reuse the existing damage formula'
Assert-Omits $eventText 'FALL_DAMAGE_IMMUNE' 'Impact damage must work for fall-immune entities without special-casing them'
Assert-Omits $logicText 'FALL_DAMAGE_IMMUNE' 'Impact logic must not special-case fall immunity'
Assert-Omits $logicText 'shouldApplyDirectDamage' 'Old shouldApplyDirectDamage helper must stay removed'

# ---- 离地确认 / 最高点 / 实际下落距离 / 延后一 tick 防止与 LivingFallEvent 抢跑 ----
Assert-Contains $eventText 'TAG_FALL_AIRBORNE' 'Impact damage must require actual airborne movement'
Assert-Contains $eventText 'TAG_FALL_MAX_Y' 'Airborne peak Y must be tracked'
Assert-Contains $eventText 'TAG_FALL_DISTANCE' 'Actual fall distance must be recorded'
Assert-Contains $eventText 'TAG_FALL_LANDED_TICK' 'Landing detection must be recorded'
Assert-Contains $eventText 'now > data\.getLong\(TAG_FALL_LANDED_TICK\)' 'Tick settlement must wait one tick so LivingFallEvent can settle first'
Assert-Contains $eventText 'data\.putDouble\(TAG_FALL_MAX_Y, entity\.getY\(\)\)' 'Peak Y must update while rising'
Assert-Contains $eventText 'Math\.max\(0\.0D, maxY - y\)' 'Actual fall distance must be peak Y minus landing Y'

# ---- 状态清理 ----
foreach ($tag in @('TAG_FALL_AMP_UNTIL', 'TAG_FALL_AIRBORNE', 'TAG_FALL_MAX_Y', 'TAG_FALL_DISTANCE', 'TAG_FALL_SETTLED', 'TAG_FALL_LANDED_TICK')) {
    Assert-Contains $eventText ("data\.remove\(" + $tag + "\)") ("Cleanup must remove " + $tag)
}
Assert-Contains $eventText 'TRACKED\.remove\(entity\.getUUID\(\)\)' 'Cleanup must remove the tracked UUID'
Assert-Contains $eventText 'entity\.isRemoved\(\)' 'Removed entities must clear fall state'
Assert-Contains $eventText '!entity\.isAlive\(\)' 'Dead entities must clear fall state'
Assert-Contains $eventText 'getGameTime\(\) > until' 'Expired marks must be cleared'
Assert-Contains $eventText 'isInWater\(\)' 'Water landing must clear the pending mark'
Assert-Contains $eventText 'isInLava\(\)' 'Lava landing must clear the pending mark'
Assert-Contains $eventText 'EntityLeaveLevelEvent' 'Leaving the level (including dimension change) must clear fall state'
Assert-Contains $eventText 'PlayerLoggedInEvent' 'Login must clear fall state'
Assert-Contains $eventText 'PlayerLoggedOutEvent' 'Logout must clear fall state'
Assert-Contains $eventText 'PlayerRespawnEvent' 'Respawn must clear fall state'
Assert-Contains $eventText 'clearFallState\(target\)' 'Re-launching must clear the previous state first'

# ---- 性能约束 ----
Assert-Contains $eventText 'TRACKED\.contains\(entity\.getUUID\(\)\)' 'Hot-path handlers must keep the TRACKED fast filter'
Assert-Omits $eventText 'getAllEntities\(' 'Heavy axe must never scan every entity per tick'
Assert-Contains $eventText 'isClientSide' 'Damage settlement must only run on the logical server'
Assert-Contains $logicText 'boostedDistance' 'Pure fall distance helper is missing'
Assert-Contains $logicText 'multipliedMultiplier' 'Pure multiplier helper is missing'
Assert-Contains $logicText 'fallDamage' 'Pure fall damage helper is missing'
Assert-Contains $logicText 'needsHealthFallback' 'Pure fallback decision helper is missing'
Assert-Contains $logicText 'fallbackHealth' 'Pure fallback health helper is missing'

$javac = 'C:\Program Files\Java\jdk-17\bin\javac.exe'
$java = 'C:\Program Files\Java\jdk-17\bin\java.exe'
if (-not (Test-Path -LiteralPath $javac)) {
    throw 'JDK 17 javac is required for the pure logic test'
}
if (-not (Test-Path -LiteralPath $java)) {
    throw 'JDK 17 java is required for the pure logic test'
}
if (-not (Test-Path -LiteralPath $testSourcePath)) {
    throw 'HeavyAxeFallLogicTest is missing'
}

$testOutputDir = Join-Path $projectRoot 'build/tmp/heavy_axe_logic_test'
$resolvedProjectRoot = [IO.Path]::GetFullPath($projectRoot).TrimEnd('\') + '\'
$resolvedTestOutputDir = [IO.Path]::GetFullPath($testOutputDir)
if (-not $resolvedTestOutputDir.StartsWith($resolvedProjectRoot, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'test output must stay inside the repository'
}
if (Test-Path -LiteralPath $resolvedTestOutputDir) {
    Remove-Item -LiteralPath $resolvedTestOutputDir -Recurse -Force
}
New-Item -ItemType Directory -Path $resolvedTestOutputDir -Force | Out-Null

& $javac -encoding UTF-8 -d $resolvedTestOutputDir $logicPath $testSourcePath
if ($LASTEXITCODE -ne 0) {
    throw 'HeavyAxeFallLogic and HeavyAxeFallLogicTest failed to compile'
}
& $java -cp $resolvedTestOutputDir com.uniye.mysticartifacts.item.impl.HeavyAxeFallLogicTest
if ($LASTEXITCODE -ne 0) {
    throw 'HeavyAxeFallLogicTest failed'
}

Write-Output 'Heavy Axe impact contract passed.'
