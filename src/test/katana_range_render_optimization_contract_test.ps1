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

if ($configText -notmatch 'KatanaGhostSlashRange') {
    throw 'Katana ghost slash range is not configurable'
}
if ($configText -notmatch 'defineInRange\("KatanaGhostSlashRange",\s*12\.0') {
    throw 'Katana ghost slash range default is not 12 blocks'
}
if ($entityText -match 'GHOST_RANGE\s*=\s*5\.0D') {
    throw 'Katana slash still uses the old five-block hardcoded range'
}
if ($entityText -notmatch 'Config\.KatanaGhostSlashRange') {
    throw 'Katana slash entity does not use the configurable range'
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
if ($entityText -notmatch 'rangeCapped' -or $entityText -notmatch 'remaining / stepLength') {
    throw 'Katana ghost slash does not cap the final step to the configured range'
}
if ($ghostRendererText -notmatch 'FAR_EFFECT_DISTANCE_SQR' -or $ghostRendererText -notmatch 'distanceSqr <= FAR_EFFECT_DISTANCE_SQR') {
    throw 'Ghost wave renderer does not simplify glow/trails at far distance'
}

Write-Output 'katana range and render optimization contract: PASS'
