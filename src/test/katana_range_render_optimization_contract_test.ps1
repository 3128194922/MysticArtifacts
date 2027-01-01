$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$configPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/Config.java'
$entityPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/entity/KatanaSlashEntity.java'
$meshPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaSlashMesh.java'
$rendererPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaSlashRenderer.java'
$circleRendererPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaCircleSlashRenderer.java'
$ghostRendererPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaGhostWaveRenderer.java'
$configText = Get-Content -Raw $configPath
$entityText = Get-Content -Raw $entityPath
$meshText = Get-Content -Raw $meshPath
$rendererText = Get-Content -Raw $rendererPath
$circleRendererText = Get-Content -Raw $circleRendererPath
$ghostRendererText = Get-Content -Raw $ghostRendererPath

if ($configText -match 'KatanaGhostSlashRange') {
    throw 'Katana ghost slash range config should be removed after cancelling the distance limit'
}
if ($entityText -match 'Config\.KatanaGhostSlashRange|effectiveGhostRange|rangeCapped|remaining / stepLength') {
    throw 'Katana ghost slash still caps travel distance by configured range'
}
if ($entityText -notmatch 'GHOST_LIFETIME_TICKS = 60' -or $entityText -notmatch 'GHOST_TRAVEL_TICKS = GHOST_LIFETIME_TICKS - GHOST_FADE_TICKS') {
    throw 'Katana ghost slash lifetime must be 3 seconds (60 ticks including fade)'
}
if ($entityText -notmatch 'if \(this\.tickCount >= GHOST_TRAVEL_TICKS\) \{\s*enterGhostFade\(\)') {
    throw 'Katana ghost slash must enter visual fade when the 3s lifetime expires'
}
$geometryPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/entity/KatanaGhostWaveGeometry.java'
$geometryText = Get-Content -Raw $geometryPath
if ($geometryText -match 'effectiveGhostRange|DEFAULT_RANGE|MAX_RANGE|MIN_RANGE') {
    throw 'Katana geometry still contains removed distance-limit helpers'
}
if ($meshText -notmatch 'KatanaSlashRenderProfile') {
    throw 'Katana mesh does not use the precomputed render profile'
}
if ($rendererText -notmatch 'KatanaGhostWaveRenderer\.render') {
    throw 'Katana slash renderer does not delegate to the ghost wave renderer'
}
if ($circleRendererText -notmatch 'segmentsForDistanceSqr') {
    throw 'Katana circle slash renderer does not select a distance-based LOD'
}
if ($ghostRendererText -notmatch 'FAR_EFFECT_DISTANCE_SQR' -or $ghostRendererText -notmatch 'distanceSqr <= FAR_EFFECT_DISTANCE_SQR') {
    throw 'Ghost wave renderer does not simplify glow/trails at far distance'
}

Write-Output 'katana range and render optimization contract: PASS'
