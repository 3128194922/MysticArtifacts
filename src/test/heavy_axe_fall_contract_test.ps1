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

Assert-Omits $itemText 'getPersistentData\(\)' 'HeavyAxeItem must not manage fall state directly'
Assert-Contains $itemText 'HeavyAxeEvents\.markLaunched\(target, serverLevel\)' 'HeavyAxeItem must mark the target only through HeavyAxeEvents after applying launch velocity'
Assert-Contains $itemText 'Config\.HeavyAxeLaunchHorizontal' 'HeavyAxeItem must keep the horizontal launch for every target including fall-immune ones'
Assert-Contains $itemText 'Config\.HeavyAxeLaunchVertical' 'HeavyAxeItem must keep the vertical launch for every target including fall-immune ones'
Assert-Contains $itemText 'return super\.hurtEnemy\(stack, target, attacker\);' 'HeavyAxeItem must keep normal melee attack damage'

foreach ($pair in @(
        @($itemText, 'HeavyAxeItem'),
        @($eventText, 'HeavyAxeEvents'),
        @($logicText, 'HeavyAxeFallLogic'))) {
    Assert-Omits $pair[0] 'damageSources\(\)\.generic|\.generic\(\)' ($pair[1] + ' must not use generic damage to bypass fall immunity')
    Assert-Omits $pair[0] 'damageSources\(\)\.magic|DamageTypes\.GENERIC' ($pair[1] + ' must not use non-fall bypass damage')
}

Assert-Omits $eventText 'FALL_DAMAGE_IMMUNE' 'Fall-immune entities must not be special-cased'
Assert-Omits $logicText 'FALL_DAMAGE_IMMUNE' 'Fall-immune entities must not be special-cased in fall logic'
Assert-Omits $logicText 'shouldApplyDirectDamage' 'shouldApplyDirectDamage must be removed'
Assert-Omits $eventText 'shouldApplyDirectDamage' 'heal-by-direct-damage fallback must be removed'
Assert-Omits $eventText 'setHealth\(' 'Fall damage must never modify health directly'
Assert-Omits $eventText '\.hurt\(' 'Fall damage must be settled by vanilla LivingFallEvent, not a direct hurt fallback'
Assert-Omits $eventText 'applyDirectFallDamage|applyFallbackDamage' 'Direct fall fallback helpers must be removed'
Assert-Omits $eventText 'MobEffects\.JUMP' 'Jump boost must be left to vanilla instead of being compensated with direct damage'
Assert-Omits $eventText 'multiplierZeroed' 'A zeroed event multiplier must be respected instead of replaced'
Assert-Omits $eventText 'TAG_FALL_MAX_Y' 'Unused tick fallback height tracking must be removed'
Assert-Contains $eventText 'LivingFallEvent' 'LivingFallEvent must be the settlement path'
Assert-Contains $eventText 'event\.setDistance\(distance\)' 'LivingFallEvent must raise the equivalent fall distance'
Assert-Contains $eventText 'event\.setDamageMultiplier\(multiplier\)' 'LivingFallEvent must apply the configured fall multiplier'
Assert-Contains $eventText 'HeavyAxeFallLogic\.boostedDistance\(\s*event\.getDistance\(\),\s*Config\.HeavyAxeFallDistanceBonus\)' 'Fall distance bonus must be added to the actual event distance'
Assert-Contains $eventText 'HeavyAxeFallLogic\.multipliedMultiplier\(\s*event\.getDamageMultiplier\(\),\s*Config\.HeavyAxeFallDamageMultiplier\)' 'Configured multiplier must compose with the event multiplier'
Assert-Contains $eventText 'event\.isCanceled\(\)' 'Canceled LivingFallEvent from vanilla or other mods must be respected'
Assert-Contains $eventText 'getAbilities\(\)\.invulnerable' 'Creative invulnerability must be respected'
Assert-Contains $eventText 'isSpectator\(\)' 'Spectator invulnerability must be respected'
Assert-Contains $eventText 'entity\.invulnerableTime = 0;' 'Short-fall invulnerability frames must be cleared before fall damage'
Assert-Contains $eventText 'isInWater\(\)' 'Water landing must clear the pending fall mark'

Assert-Contains $eventText 'LivingEvent\.LivingTickEvent' 'Tick handler must remain for state maintenance and cleanup'
Assert-Omits $eventText '\.damage\(|setHealth\(' 'Tick handler must not deal direct damage'
Assert-Contains $eventText 'TAG_FALL_AIRBORNE' 'Fall boost must require actual airborne movement'
Assert-Contains $eventText 'data\.remove\(TAG_FALL_AMP_UNTIL\)' 'Fall expiry tag must be cleared'
Assert-Contains $eventText 'data\.remove\(TAG_FALL_AIRBORNE\)' 'Fall airborne tag must be cleared'
Assert-Contains $eventText 'entity\.isRemoved\(\)' 'Removed entities must clear fall state'
Assert-Contains $eventText '!entity\.isAlive\(\)' 'Dead entities must clear fall state'
Assert-Contains $eventText 'EntityLeaveLevelEvent' 'Leaving the level must clear fall state'
Assert-Contains $eventText 'PlayerLoggedInEvent' 'Login must clear fall state'
Assert-Contains $eventText 'PlayerLoggedOutEvent' 'Logout must clear fall state'
Assert-Contains $eventText 'PlayerRespawnEvent' 'Respawn must clear fall state'
Assert-Contains $eventText 'getGameTime\(\) > until' 'Expired marks must be cleared'
Assert-Contains $logicText 'boostedDistance' 'Pure fall distance helper is missing'
Assert-Contains $logicText 'multipliedMultiplier' 'Pure multiplier helper is missing'
Assert-Contains $logicText 'fallDamage' 'Pure fall damage helper is missing'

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

Write-Output 'Heavy Axe fall contract passed.'
