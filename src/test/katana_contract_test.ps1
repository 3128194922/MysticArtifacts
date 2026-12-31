$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$itemPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/item/impl/MuramasaItem.java'
$eventsPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/event/KatanaEvents.java'
$slashPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/entity/KatanaSlashEntity.java'
$circlePath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/entity/KatanaCircleSlashEntity.java'
$entitiesPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/init/ModEntities.java'
$mainPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/MysticArtifacts.java'
$clientModEventsPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/ClientModEvents.java'
$modelPath = Join-Path $projectRoot 'main/resources/assets/mysticartifacts/models/item/katana.json'
$mixinPath = Join-Path $projectRoot 'main/resources/mysticartifacts.mixins.json'
$slashTexturePath = Join-Path $projectRoot 'main/resources/assets/mysticartifacts/textures/entity/katana_slash.png'
$sheathedTexturePath = Join-Path $projectRoot 'main/resources/assets/mysticartifacts/textures/item/katana_sheathed.png'
$meshPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaSlashMesh.java'
$rendererPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaSlashRenderer.java'
$circleRendererPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaCircleSlashRenderer.java'

$itemText = Get-Content -Raw $itemPath
$eventsText = Get-Content -Raw $eventsPath
$slashText = if (Test-Path $slashPath) { Get-Content -Raw $slashPath } else { '' }
$circleText = if (Test-Path $circlePath) { Get-Content -Raw $circlePath } else { '' }
$entitiesText = Get-Content -Raw $entitiesPath
$clientModEventsText = Get-Content -Raw $clientModEventsPath
$modelText = Get-Content -Raw $modelPath
$mixinText = Get-Content -Raw $mixinPath
$meshText = if (Test-Path $meshPath) { Get-Content -Raw $meshPath } else { '' }
$rendererText = if (Test-Path $rendererPath) { Get-Content -Raw $rendererPath } else { '' }
$circleRendererText = if (Test-Path $circleRendererPath) { Get-Content -Raw $circleRendererPath } else { '' }
$failures = [System.Collections.Generic.List[string]]::new()

if ($itemText -match 'applyDirectHealthCost') {
    $failures.Add('MuramasaItem still contains the removed direct health cost')
}
if ($itemText -notmatch 'KatanaState\.addEnergy') {
    $failures.Add('MuramasaItem does not delegate energy changes to KatanaState')
}
if ($eventsText -notmatch 'KatanaState\.addEnergy\(usedStack, KatanaState\.CHARGE_PER_PARRY\)') {
    $failures.Add('KatanaEvents does not restore configured energy for a successful parry')
}
if (-not (Test-Path $slashPath) -or $slashText -notmatch 'playerAttack') {
    $failures.Add('KatanaSlashEntity is missing or does not use playerAttack damage')
}
if (-not (Test-Path $circlePath) -or $circleText -notmatch 'playerAttack') {
    $failures.Add('KatanaCircleSlashEntity is missing or does not use playerAttack damage')
}
if ($entitiesText -notmatch 'KATANA_SLASH' -or $entitiesText -notmatch 'KATANA_CIRCLE_SLASH') {
    $failures.Add('ModEntities does not register both katana slash entity types')
}
if ($itemText -notmatch 'KatanaSlashEntity\.createDash') {
    $failures.Add('MuramasaItem does not create the dash slash entity')
}
if ($itemText -notmatch 'KatanaState\.openGhost\(stack, level\)') {
    $failures.Add('MuramasaItem does not open its demon form after a full-charge dash')
}
if ($eventsText -notmatch 'AttackEntityEvent') {
    $failures.Add('KatanaEvents does not handle open left-click entity attacks')
}
if (-not (Test-Path $slashTexturePath) -or -not (Test-Path $sheathedTexturePath)) {
    $failures.Add('Katana slash or sheathed texture resource is missing')
}
if ($clientModEventsText -notmatch 'EntityRenderers\.register\(ModEntities\.KATANA_SLASH' -or
    $clientModEventsText -notmatch 'EntityRenderers\.register\(ModEntities\.KATANA_CIRCLE_SLASH') {
    $failures.Add('Katana entity renderers are not registered')
}
if ($meshText -notmatch 'renderHalfMoonLayer' -or $meshText -notmatch 'uvOffset' -or
    $meshText -notmatch 'ARC_SEGMENTS' -or $meshText -notmatch 'HALF_MOON_ANGLE_DEGREES') {
    $failures.Add('Katana mesh does not generate the procedural half-moon geometry')
}
if ($slashText -notmatch 'getRotationOffset' -or $slashText -notmatch 'getRotationRoll' -or
    $slashText -notmatch 'getBaseSize') {
    $failures.Add('Katana slash entity lacks SlashBlade-compatible render state')
}
if ($circleText -notmatch 'getRotationOffset' -or $circleText -notmatch 'getRotationRoll' -or
    $circleText -notmatch 'getBaseSize') {
    $failures.Add('Katana circle entity lacks SlashBlade-compatible render state')
}
if ($rendererText -notmatch 'baseAlpha' -or $rendererText -notmatch 'renderBloodArcLayer' -or
    $rendererText -notmatch 'KatanaGhostWaveRenderer\.render') {
    $failures.Add('Katana slash renderer must keep the dash arc and delegate ghost slash to the ghost wave renderer')
}
if ($circleRendererText -notmatch 'float alpha\s*=\s*opening \* closing \* pulse' -or $circleRendererText -notmatch 'renderHalfMoonLayer') {
    $failures.Add('Katana circle renderer does not render its pulsing half-moon core')
}
if ($mixinText -notmatch 'KatanaModelMixin' -or $mixinText -notmatch 'KatanaRenderMixin') {
    $failures.Add('Katana first-person guard mixins are not enabled')
}
if ($slashText -notmatch 'boolean serverSide\s*=\s*!this\.level\(\)\.isClientSide' -or $slashText -notmatch 'if \(serverSide\)') {
    $failures.Add('Katana slash entity can be discarded on the client before it renders')
}
if ($circleText -notmatch 'if \(!this\.level\(\)\.isClientSide\)') {
    $failures.Add('Katana circle entity can be discarded on the client before it renders')
}
if ($modelText -notmatch 'mysticartifacts:open' -or $modelText -notmatch 'katana_sheathed' -or
    $modelText -notmatch 'katana_open') {
    $failures.Add('Katana item model does not switch between sheathed and open textures')
}
if ($slashText -match 'SlashBlade|resharped' -or $circleText -match 'SlashBlade|resharped') {
    $failures.Add('Katana slash entities reference SlashBlade resources')
}

if ($failures.Count -gt 0) {
    $failures | ForEach-Object { Write-Error $_ }
    exit 1
}

Write-Output 'katana contract: PASS'
