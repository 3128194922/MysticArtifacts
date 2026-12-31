$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$mainRoot = Join-Path $projectRoot 'src/main'
$packet = Get-Content -Raw (Join-Path $mainRoot 'java/com/uniye/mysticartifacts/network/FlagSpearTrailPacket.java')
$state = Get-Content -Raw (Join-Path $mainRoot 'java/com/uniye/mysticartifacts/client/flag/FlagSpearClientState.java')
$renderer = Get-Content -Raw (Join-Path $mainRoot 'java/com/uniye/mysticartifacts/client/flag/FlagSpearRenderer.java')
$renderTypes = Get-Content -Raw (Join-Path $mainRoot 'java/com/uniye/mysticartifacts/client/flag/FlagSpearRenderTypes.java')
$profile = Get-Content -Raw (Join-Path $mainRoot 'java/com/uniye/mysticartifacts/client/flag/FlagSpearTrailProfile.java')
$sphericalPath = Join-Path $mainRoot 'java/com/uniye/mysticartifacts/client/flag/FlagSpearSphericalPath.java'

# 旧球面轨迹必须移除，替换为带方向/武器运动轨迹/旗面面积的 Ribbon 攻击表现
if (Test-Path $sphericalPath) {
    throw 'Old spherical trail path still exists'
}
if ($renderer -match 'FlagSpearSphericalPath' -or $packet -match 'SphericalPath') {
    throw 'Code still references the spherical trail'
}
if ($renderer -match 'progress\s*\*\s*Math\.PI\s*\*\s*2') {
    throw 'Renderer still contains a full-circle ring calculation'
}

# 事件包只同步时间轴参数
if ($packet -notmatch 'long\s+seed' -or $packet -notmatch 'writeLong\(' -or $packet -notmatch 'readLong\(') {
    throw 'Swing packet does not carry a timeline seed'
}
if ($packet -notmatch 'writeByte\(message\.stage\)' -or $packet -notmatch 'writeVarInt\(message\.duration\)' -or
    $packet -notmatch 'startGameTime' -or $packet -notmatch 'originX') {
    throw 'Swing packet does not encode stage/origin/duration/startGameTime'
}
if ($state -notmatch 'acceptSwing\s*\(') {
    throw 'Client state does not accept swing timeline events'
}
if ($state -notmatch 'currentTick - fx\.startGameTime\(\)' -or $state -notmatch 'iterator\.remove\(\)') {
    throw 'Client state does not expire finished swings'
}

# 连续 Ribbon 网格：时间轴窗口 + 内外缘 + 四层贴图 + 追加混合
if ($renderer -notmatch 'FlagSpearSwingTimeline\.ribbonWindow' -or $renderer -notmatch 'WINDOW\[0\]' -or $renderer -notmatch 'WINDOW\[1\]') {
    throw 'Ribbon has no timeline head/tail window'
}
if ($renderer -notmatch 'drawRibbon\(' -or $renderer -notmatch 'swingDir\(') {
    throw 'Renderer has no continuous ribbon mesh generation'
}
if ($renderer -notmatch 'innerRatio' -or $renderer -notmatch 'outerRatio') {
    throw 'Ribbon mesh has no inner/outer edge width'
}
if ($renderer -notmatch 'FlagSpearRenderTypes\.slashRed\(\)' -or $renderer -notmatch 'FlagSpearRenderTypes\.slashGold\(\)' -or
    $renderer -notmatch 'FlagSpearRenderTypes\.slashCore\(\)' -or $renderer -notmatch 'FlagSpearRenderTypes\.slashNoise\(\)') {
    throw 'Ribbon missing red/gold/core/noise texture layers'
}
if ($renderer -notmatch 'CORE_WIDTH_RATIO') {
    throw 'Core layer width is not derived from CORE_WIDTH_RATIO'
}
if ($renderer -notmatch 'FlagSpearRenderTypes\.rune\(\)' -or $renderer -notmatch 'RUNE_START_PROGRESS' -or
    $renderer -notmatch 'FINISHER_RUNES') {
    throw 'Finisher rune layer is missing'
}
if ($renderer -notmatch 'FlagSpearRenderTypes\.fragment\(\)' -or $renderer -notmatch 'FlagSpearRenderTypes\.sparkle\(\)' -or
    $renderer -notmatch 'FlagSpearRenderTypes\.groundWave\(\)') {
    throw 'Fragment/sparkle/ground wave layers are missing'
}
if ($renderTypes -notmatch 'ADDITIVE_TRANSPARENCY' -or $renderTypes -notmatch 'TRANSLUCENT_TRANSPARENCY') {
    throw 'Ribbon layers need explicit normal/additive blend states'
}
if ($profile -notmatch 'MAX_SWINGS\s*=\s*24' -or $profile -notmatch 'RIBBON_SAMPLES\s*=\s*28' -or
    $profile -notmatch 'OUTER_OVERSHOOT' -or $profile -notmatch 'CULL_DISTANCE_SQR') {
    throw 'Trail profile limits (sample/window/cull) missing'
}
if ($renderer -notmatch 'samplesForDistance\(' -or $renderer -notmatch 'CULL_DISTANCE_SQR') {
    throw 'FX renderer lacks distance LOD / culling'
}

Write-Output 'flag spear ribbon trail contract: PASS'
