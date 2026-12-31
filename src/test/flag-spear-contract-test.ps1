$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$mainRoot = Join-Path $projectRoot 'src/main'

$requiredFiles = @(
    'java/com/uniye/mysticartifacts/item/impl/FlagSpearItem.java',
    'java/com/uniye/mysticartifacts/entity/FlagSpearEntity.java',
    'java/com/uniye/mysticartifacts/entity/FlagSpearPlantMath.java',
    'java/com/uniye/mysticartifacts/event/FlagSpearEvents.java',
    'java/com/uniye/mysticartifacts/network/FlagSpearTrailPacket.java',
    'java/com/uniye/mysticartifacts/client/network/ClientPacketHandler.java',
    'java/com/uniye/mysticartifacts/client/flag/FlagSpearClientState.java',
    'java/com/uniye/mysticartifacts/client/flag/FlagSpearRenderer.java',
    'java/com/uniye/mysticartifacts/client/flag/FlagSpearRenderTypes.java',
    'java/com/uniye/mysticartifacts/client/flag/FlagSpearModel.java',
    'java/com/uniye/mysticartifacts/client/flag/FlagSpearItemRenderer.java',
    'java/com/uniye/mysticartifacts/client/flag/FlagSpearItemClient.java',
    'java/com/uniye/mysticartifacts/client/flag/FlagSpearEntityRenderer.java',
    'java/com/uniye/mysticartifacts/client/flag/FlagSpearClothMath.java',
    'java/com/uniye/mysticartifacts/client/flag/FlagSpearSwingTimeline.java',
    'java/com/uniye/mysticartifacts/client/flag/FlagSpearTrailProfile.java',
    'resources/assets/mysticartifacts/models/item/flag_spear.json',
    'resources/assets/mysticartifacts/models/item/flag_spear_handheld.json',
    'resources/assets/mysticartifacts/models/item/flag_spear_thrown.json',
    'resources/assets/mysticartifacts/textures/item/flag_spear.png',
    'resources/assets/mysticartifacts/textures/item/flag_spear_held.png',
    'resources/assets/mysticartifacts/textures/item/flag_spear_thrown.png'
)

foreach ($relativePath in $requiredFiles) {
    if (-not (Test-Path (Join-Path $mainRoot $relativePath))) {
        throw "Missing flag spear file: $relativePath"
    }
}

function Read-Main([string]$relative) {
    return Get-Content -Raw (Join-Path $mainRoot $relative)
}

function Assert-Vector([object]$actual, [double[]]$expected, [string]$label, [double]$tolerance) {
    if ($null -eq $actual -or $actual.Count -ne 3) {
        throw "$label must have exactly 3 components"
    }
    for ($i = 0; $i -lt 3; $i++) {
        if ([Math]::Abs([double]$actual[$i] - $expected[$i]) -gt $tolerance) {
            throw "$label expected [$($expected -join ', ')], got [$($actual -join ', ')]"
        }
    }
}

function Rotate-ItemEuler([double[]]$vector, [double[]]$rotation) {
    $rx = $rotation[0] * [Math]::PI / 180.0
    $ry = $rotation[1] * [Math]::PI / 180.0
    $rz = $rotation[2] * [Math]::PI / 180.0
    $x = [double]$vector[0]
    $y = [double]$vector[1]
    $z = [double]$vector[2]
    # ItemTransform uses JOML rotationXYZ: matrix Rx * Ry * Rz, vector applies Rz first.
    $x1 = $x * [Math]::Cos($rz) - $y * [Math]::Sin($rz)
    $y1 = $x * [Math]::Sin($rz) + $y * [Math]::Cos($rz)
    $x2 = $x1 * [Math]::Cos($ry) + $z * [Math]::Sin($ry)
    $z2 = -$x1 * [Math]::Sin($ry) + $z * [Math]::Cos($ry)
    $y3 = $y1 * [Math]::Cos($rx) - $z2 * [Math]::Sin($rx)
    $z3 = $y1 * [Math]::Sin($rx) + $z2 * [Math]::Cos($rx)
    return @($x2, $y3, $z3)
}

function Arm-SpaceDirection([double[]]$displayDirection) {
    # ItemInHandLayer applies Rx(-90) then Ry(180) (post-multiplied: Rx(-90) * Ry(180)).
    return Rotate-ItemEuler $displayDirection @(-90.0, 180.0, 0.0)
}

function Get-EffectiveItemRotation([object]$transform, [bool]$leftHand) {
    $rotation = @([double]$transform.rotation[0], [double]$transform.rotation[1], [double]$transform.rotation[2])
    if ($leftHand) { $rotation[1] = -$rotation[1]; $rotation[2] = -$rotation[2] }
    return $rotation
}
function Get-EffectiveItemTranslation([object]$transform, [bool]$leftHand) {
    $translation = @([double]$transform.translation[0], [double]$transform.translation[1], [double]$transform.translation[2])
    if ($leftHand) { $translation[0] = -$translation[0] }
    return $translation
}

function Assert-GripAtPalm([object]$transform, [string]$label, [bool]$leftHand, [double]$gripModelY, [double]$rendererGripOffset, [double]$rendererModelScale) {
    $rotation = Get-EffectiveItemRotation $transform $leftHand
    $translation = Get-EffectiveItemTranslation $transform $leftHand
    $displayScale = [double]$transform.scale[1]
    # Renderer centered coord = (0,-0.58,0) + 0.42 * vertex; point at item origin is v=0.58/0.42.
    $localGripY = $rendererGripOffset + $gripModelY * $rendererModelScale
    $itemSpaceGripY = $localGripY * $displayScale
    $rotated = Rotate-ItemEuler @(0.0, $itemSpaceGripY, 0.0) $rotation
    $result = @(
        ($rotated[0] + $translation[0] * 0.0625),
        ($rotated[1] + $translation[1] * 0.0625),
        ($rotated[2] + $translation[2] * 0.0625)
    )
    Assert-Vector $result @(0.0, 0.0, 0.0) "$label grip point must land on palm anchor" 0.0005
    $probeModelY = $gripModelY + 0.5
    $probeItemY = ($rendererGripOffset + $probeModelY * $rendererModelScale) * $displayScale
    $probeRotated = Rotate-ItemEuler @(0.0, $probeItemY, 0.0) $rotation
    $probe = @(
        ($probeRotated[0] + $translation[0] * 0.0625),
        ($probeRotated[1] + $translation[1] * 0.0625),
        ($probeRotated[2] + $translation[2] * 0.0625)
    )
    $poleDisplay = Rotate-ItemEuler @(0.0, 1.0, 0.0) $rotation
    $axisScale = 0.5 * $rendererModelScale * $displayScale
    $pdx = [double]$poleDisplay[0] * $axisScale
    $pdy = [double]$poleDisplay[1] * $axisScale
    $pdz = [double]$poleDisplay[2] * $axisScale
    Assert-Vector $probe @($pdx, $pdy, $pdz) "$label pole axis must pass through palm" 0.0005
}

$itemsText = Read-Main 'java/com/uniye/mysticartifacts/init/ModItems.java'
$creativeTabText = Read-Main 'java/com/uniye/mysticartifacts/init/ModCreativeModTabs.java'
$itemText = Read-Main 'java/com/uniye/mysticartifacts/item/impl/FlagSpearItem.java'
$entityText = Read-Main 'java/com/uniye/mysticartifacts/entity/FlagSpearEntity.java'
$eventText = Read-Main 'java/com/uniye/mysticartifacts/event/FlagSpearEvents.java'
$packetText = Read-Main 'java/com/uniye/mysticartifacts/network/FlagSpearTrailPacket.java'
$networkText = Read-Main 'java/com/uniye/mysticartifacts/network/NetworkHandler.java'
$handlerText = Read-Main 'java/com/uniye/mysticartifacts/client/network/ClientPacketHandler.java'
$stateText = Read-Main 'java/com/uniye/mysticartifacts/client/flag/FlagSpearClientState.java'
$rendererText = Read-Main 'java/com/uniye/mysticartifacts/client/flag/FlagSpearRenderer.java'
$renderTypesText = Read-Main 'java/com/uniye/mysticartifacts/client/flag/FlagSpearRenderTypes.java'
$modelText = Read-Main 'java/com/uniye/mysticartifacts/client/flag/FlagSpearModel.java'
$itemRendererText = Read-Main 'java/com/uniye/mysticartifacts/client/flag/FlagSpearItemRenderer.java'
$itemClientText = Read-Main 'java/com/uniye/mysticartifacts/client/flag/FlagSpearItemClient.java'
$entityRendererText = Read-Main 'java/com/uniye/mysticartifacts/client/flag/FlagSpearEntityRenderer.java'
$clothMathText = Read-Main 'java/com/uniye/mysticartifacts/client/flag/FlagSpearClothMath.java'
$timelineText = Read-Main 'java/com/uniye/mysticartifacts/client/flag/FlagSpearSwingTimeline.java'
$clientEventsText = Read-Main 'java/com/uniye/mysticartifacts/client/ClientModEvents.java'
$modelTextJson = Read-Main 'resources/assets/mysticartifacts/models/item/flag_spear.json'
$handheldModelText = Read-Main 'resources/assets/mysticartifacts/models/item/flag_spear_handheld.json'
$thrownModelText = Read-Main 'resources/assets/mysticartifacts/models/item/flag_spear_thrown.json'
$zhText = Read-Main 'resources/assets/mysticartifacts/lang/zh_cn.json'
$enText = Read-Main 'resources/assets/mysticartifacts/lang/en_us.json'

# ---- 业务保留 ----
if ($itemsText -notmatch 'FLAG_SPEAR\s*=\s*ITEMS\.register\("flag_spear"') { throw 'Flag spear is not registered as flag_spear' }
if ($itemsText -notmatch 'new\s+FlagSpearItem') { throw 'Flag spear does not use FlagSpearItem' }
if ($creativeTabText -notmatch 'ModItems\.FLAG_SPEAR\.get\(\)') { throw 'Flag spear is missing from the creative tab' }
if ($itemText -notmatch 'MAX_CHARGE\s*=\s*6') { throw 'Flag spear max charge must stay 6' }
if ($itemText -notmatch 'THROWN_MARKER_TAG' -or $itemText -notmatch 'markThrown') { throw 'Thrown phantom marker lost' }
if ($itemText -notmatch 'chargePlayerSpear') { throw 'Recovery charge logic lost' }
if ($entityText -notmatch 'playerTouch' -or $entityText -notmatch 'this\.getOwner\(\) != player') { throw 'Owner-only recovery lost' }
if ($entityText -notmatch 'piercedIds' -or $entityText -notmatch 'onHitEntity') { throw 'Piercing throw attack lost' }
if ($entityText -notmatch 'FlagSpearGroundDuration' -or $entityText -notmatch 'FlagSpearBurstInterval' -or $entityText -notmatch 'FlagSpearBurstRange') {
    throw 'Flag spear must keep reading existing config values'
}
if ($entityText -match 'distanceToSqr\s*\(') { throw 'Planted burst still filters by spherical distance' }
if ($entityText -notmatch 'getBoundingBox\(\)\.inflate\(range\)') { throw 'Planted burst must use AABB.inflate(range)' }
if ($entityText -notmatch 'broadcastSwing\(serverLevel,\s*stageId,\s*anyHit\)') {
    throw 'Planted burst animation is not decoupled from hit result'
}
if ($entityText -notmatch 'stageId\s*=\s*\(attackCount\s*%\s*FlagSpearSwingTimeline\.MAX_STAGES\)\s*\+\s*1') {
    throw 'Planted burst must cycle the four visual stages'
}
if ($entityText -notmatch 'DATA_PLANT_NORMAL' -or $entityText -notmatch 'DATA_PLANT_OFFSET' -or $entityText -notmatch 'DATA_PLANTED' -or
    $entityText -notmatch 'DATA_PLANT_YAW' -or $entityText -notmatch 'DATA_PLANT_TICK' -or
    $entityText -notmatch 'DATA_ATTACK_STAGE' -or $entityText -notmatch 'DATA_ATTACK_START') {
    throw 'Planted pose / attack timeline sync data is incomplete'
}
if ($entityText -notmatch 'addAdditionalSaveData' -or $entityText -notmatch 'readAdditionalSaveData' -or
    $entityText -notmatch 'PlantNormalX' -or $entityText -notmatch 'PlantYaw') {
    throw 'Planted pose is not persisted to NBT'
}
if ($eventText -notmatch 'AttackEntityEvent' -or $eventText -notmatch 'ServerPlayer') { throw 'Flag spear server attack event missing' }
foreach ($token in @('performChargedSwing', 'requestEmptySwing', 'getAttackStrengthScale', 'resetAttackStrengthTicker', 'setCharge\(stack, updatedCharge\)')) {
    if ($eventText -notmatch $token) { throw "Charged swing unified entry missing: $token" }
}
$swingPacketText = Read-Main 'java/com/uniye/mysticartifacts/network/FlagSpearSwingPacket.java'
$flagClientHandlerText = Read-Main 'java/com/uniye/mysticartifacts/client/event/FlagSpearClientHandler.java'
if ($swingPacketText -notmatch 'FlagSpearEvents\.requestEmptySwing\(player\)') { throw 'Empty swing packet must delegate validation to the server event entry' }
if ($swingPacketText -match 'damage|range|charge|target|Vec3|ItemStack') { throw 'Empty swing packet must not trust client-supplied damage/range/charge/targets' }
if ($networkText -notmatch 'FlagSpearSwingPacket\.class') { throw 'Empty swing request packet is not registered' }
if ($flagClientHandlerText -notmatch 'LeftClickEmpty' -or $flagClientHandlerText -notmatch 'LeftClickBlock' -or $flagClientHandlerText -notmatch 'Action\.START') {
    throw 'Client handler must request swings on air and block clicks only at click start'
}
if ($flagClientHandlerText -notmatch 'FlagSpearItem\.getCharge\(stack\) <= 0') {
    throw 'Client handler must only send requests when the spear is charged'
}
if ($flagClientHandlerText -match 'getAttackStrengthScale') {
    throw 'Client handler must not gate on local attack strength (vanilla resets it before LeftClickEmpty)'
}
if ($eventText -notmatch 'getMainHandItem\(\)' -or $eventText -notmatch 'stack\.is\(ModItems\.FLAG_SPEAR\.get\(\)\)') { throw 'Event does not check main hand item' }
if ($eventText -notmatch 'Config\.FlagSpearBurstRange\s*\*\s*CHARGE_RANGE_MULTIPLIER' -or $eventText -notmatch 'getBoundingBox\(\)\.inflate\(range\)') {
    throw 'Charged attack does not use configured AABB range'
}
if ($eventText -match 'distanceToSqr\s*\(') { throw 'Charged attack still filters by spherical distance' }
if ($eventText -notmatch 'candidate\s*!=\s*primaryTarget') { throw 'Charged attack does not exclude the primary target' }
if ($eventText -notmatch 'ModDamageTypes\.getSource\(serverLevel,\s*ModDamageTypes\.SPEAR,\s*player,\s*player\)') { throw 'Wrong spear damage source' }
if ($eventText -notmatch 'FlagSpearTrailPacket\.send') { throw 'Charged attack does not broadcast swing event' }
if ($eventText -notmatch 'nextComboStage' -or $eventText -notmatch 'COMBO_RESET_TICKS') { throw 'Charged attack combo reset missing' }
if ($eventText -notmatch 'int updatedCharge = charge - 1' -or $eventText -notmatch 'setCharge\(stack,\s*updatedCharge\)') { throw 'Charged attack must consume exactly one charge' }

# ---- 网络事件 ----
if ($packetText -notmatch 'sourceEntityId' -or $packetText -notmatch 'sourceType' -or $packetText -notmatch 'stage' -or
    $packetText -notmatch 'startGameTime' -or $packetText -notmatch 'duration' -or $packetText -notmatch 'range' -or
    $packetText -notmatch 'seed' -or $packetText -notmatch 'flags') {
    throw 'Swing packet fields incomplete'
}
if ($packetText -notmatch 'writeLong\(' -or $packetText -notmatch 'writeDouble' -or $packetText -notmatch 'writeFloat') {
    throw 'Swing packet does not encode timeline data'
}
if ($packetText -match 'Vec3\[\]|writeIntArray|writeLongArray') { throw 'Swing packet must not stream trajectories/particles' }
if ($packetText -notmatch 'DistExecutor' -or $packetText -notmatch 'PacketDistributor\.NEAR') {
    throw 'Swing packet must route client-side and distribute to nearby clients'
}
if ($networkText -notmatch 'FlagSpearTrailPacket\.class') { throw 'Swing packet not registered' }
if ($handlerText -notmatch 'handleFlagSpearSwing') { throw 'Client handler missing handleFlagSpearSwing' }

# ---- 客户端状态 ----
if ($stateText -notmatch 'MAX_SWINGS\s*=\s*FlagSpearTrailProfile\.MAX_SWINGS') { throw 'Client swing state must be bounded by profile' }
if ($stateText -notmatch 'SWINGS\.removeIf' -or $stateText -notmatch 'SWINGS\.clear\(\)') { throw 'Client swing state cleanup missing' }
if ($stateText -notmatch 'activePlayerSwing') { throw 'Client state must expose active player swing for hand animation' }

# ---- 渲染架构 ----
if (Test-Path (Join-Path $mainRoot 'java/com/uniye/mysticartifacts/client/flag/FlagSpearSphericalPath.java')) {
    throw 'Old spherical path class was not removed'
}
if ($rendererText -notmatch 'AFTER_ENTITIES') { throw 'FX renderer must draw after entities' }
foreach ($token in @('FlagSpearRenderTypes.slashRed()', 'FlagSpearRenderTypes.slashGold()', 'FlagSpearRenderTypes.slashCore()',
        'FlagSpearRenderTypes.slashNoise()', 'FlagSpearRenderTypes.rune()', 'FlagSpearRenderTypes.fragment()',
        'FlagSpearRenderTypes.sparkle()', 'FlagSpearRenderTypes.groundWave()')) {
    if ($rendererText -notmatch [regex]::Escape($token)) { throw "FX renderer missing layer: $token" }
}
if ($rendererText -match 'FlagSpearSphericalPath' -or $rendererText -match 'progress\s*\*\s*Math\.PI\s*\*\s*2') {
    throw 'FX renderer still references spherical/full-circle trails'
}
if ($rendererText -notmatch 'FlagSpearSwingTimeline\.ribbonWindow' -or $rendererText -notmatch 'ribbonLength') {
    throw 'Ribbon window must be driven by swing timeline'
}
if ($renderTypesText -notmatch 'ADDITIVE_TRANSPARENCY' -or $renderTypesText -notmatch 'NO_CULL' -or
    $renderTypesText -notmatch 'RENDERTYPE_ENTITY_CUTOUT_NO_CULL_SHADER' -or
    $renderTypesText -notmatch 'RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER' -or
    $renderTypesText -notmatch 'false,\s*false') {
    throw 'Render types must use nearest sampling, no-cull cutout and explicit additive blend'
}
if ($renderTypesText -notmatch 'translucent\("slash_red"' -or $renderTypesText -notmatch 'additive\("slash_gold"' -or
    $renderTypesText -notmatch 'additive\("slash_core"' -or $renderTypesText -notmatch 'additive\("slash_noise"') {
    throw 'Slash layer blend modes do not match spec (red normal, gold/core/noise additive)'
}
foreach ($tex in @('entity/flag_spear/pole', 'entity/flag_spear/blade', 'entity/flag_spear/banner',
        'entity/flag_spear/banner_emissive', 'entity/flag_spear/ribbon', 'effect/flag_spear/slash_red',
        'effect/flag_spear/slash_gold', 'effect/flag_spear/slash_core', 'effect/flag_spear/slash_noise',
        'effect/flag_spear/rune_atlas', 'effect/flag_spear/sparkle', 'effect/flag_spear/fragment',
        'effect/flag_spear/ground_wave', 'effect/flag_spear/energy_line')) {
    if ($renderTypesText -notmatch [regex]::Escape($tex)) { throw "Render types missing texture binding: $tex" }
}

# ---- 共享模型与动态旗布 ----
if ($modelText -notmatch 'FlagSpearClothMath\.computeRow' -or $modelText -notmatch 'FlagSpearClothMath\.NEAR_COLUMNS' -or
    $modelText -notmatch 'FlagSpearClothMath\.NEAR_ROWS') { throw 'Model must use shared procedural cloth mesh' }
if ($clothMathText -notmatch 'NEAR_COLUMNS\s*=\s*24' -or $clothMathText -notmatch 'NEAR_ROWS\s*=\s*12' -or
    $clothMathText -notmatch 'MID_COLUMNS\s*=\s*12' -or $clothMathText -notmatch 'MID_ROWS\s*=\s*6' -or
    $clothMathText -notmatch 'FAR_COLUMNS\s*=\s*6' -or $clothMathText -notmatch 'FAR_ROWS\s*=\s*3') {
    throw 'Cloth LOD must be 24x12 / 12x6 / 6x3'
}
if ($clothMathText -notmatch 'Math\.pow\(u,\s*1\.4D\)' -or $clothMathText -notmatch 'waveB' -or $clothMathText -notmatch 'waveC') {
    throw 'Cloth wave formula does not match reference math'
}
foreach ($state in @('IDLE', 'MOVING', 'WINDUP', 'SWEEP', 'REVERSE', 'FINISHER', 'RECOVERY', 'FLYING', 'PLANTED', 'PLANTED_ATTACK')) {
    if ($clothMathText -notmatch "\b$state\b") { throw "Cloth state missing: $state" }
}
if ($clothMathText -match 'Math\.random\(|new Random|nextFloat\(\)') { throw 'Cloth must not use per-frame random phases' }
if ($modelText -match 'Vec3|new ArrayList|new HashMap') { throw 'Shared model should avoid per-frame allocations' }
if ($modelText -notmatch 'TEX_ENERGY_LINE|energyLine\(\)' -or $modelText -notmatch 'bannerEmissive\(\)') {
    throw 'Model missing energy line / emissive banner layer'
}
if ($modelText -notmatch 'renderPole' -or $modelText -notmatch 'renderBlades' -or $modelText -notmatch 'renderRibbon') {
    throw 'Model must split pole, blades and ribbon'
}

# ---- 物品渲染 ----
if ($itemClientText -notmatch 'getCustomRenderer' -or $itemClientText -notmatch 'FlagSpearItemRenderer\.instance\(\)') {
    throw 'Item must install custom renderer through IClientItemExtensions'
}
if ($itemClientText -notmatch 'applyForgeHandTransform' -or $itemClientText -notmatch 'return true') {
    throw 'First-person custom hand transform missing'
}
if ($itemRendererText -notmatch 'extends BlockEntityWithoutLevelRenderer' -or
    $itemRendererText -notmatch 'renderByItem' -or $itemRendererText -notmatch 'FlagSpearModel\.render') {
    throw 'Item renderer must use BlockEntityWithoutLevelRenderer and shared model'
}
if ($itemText -notmatch 'FlagSpearItemClient') { throw 'FlagSpearItem does not install FlagSpearItemClient' }
if ($itemClientText -notmatch 'handWeight\(stage, age\)' -or $itemRendererText -notmatch 'Axis.YP.rotationDegrees\(poleTurn\)' -or
    $rendererText -notmatch 'aimVisibility\(' -or $rendererText -notmatch 'getCameraType\(\).isFirstPerson\(\)') {
    throw 'Flag spear needs full recovery, outward cloth rotation and local first-person aim protection'
}
if ($modelText -notmatch 'bannerLayer\(buffer.getBuffer\(FlagSpearRenderTypes.banner\(\)\)' -or
    $modelText -notmatch 'bannerLayer\(buffer.getBuffer\(FlagSpearRenderTypes.bannerEmissive\(\)\)') {
    throw 'Submit banner color before requesting the emissive material'
}

# ---- 实体渲染 ----
if ($entityRendererText -notmatch 'extends EntityRenderer<FlagSpearEntity>') { throw 'Entity renderer must extend EntityRenderer' }
if ($entityRendererText -notmatch 'getPlantPose\(\)' -or $entityRendererText -notmatch 'getPlantHitPos\(\)') {
    throw 'Entity renderer must rebuild planted pose from synced data'
}
if ($entityRendererText -notmatch 'ClothState\.FLYING' -or $entityRendererText -notmatch 'ClothState\.PLANTED' -or
    $entityRendererText -notmatch 'ClothState\.PLANTED_ATTACK|ClothState\.WINDUP') {
    throw 'Entity renderer missing flying/planted/planted-attack cloth states'
}
if ($entityRendererText -notmatch 'getAttackStage\(\)' -or $entityRendererText -notmatch 'getAttackStart\(\)') {
    throw 'Planted attack animation must read synced stage/start'
}
if ($entityRendererText -match 'cameraOrientation|billboard') { throw 'Planted/held spear must not always face the camera' }

# ---- 注册与模型 ----
if ($clientEventsText -notmatch 'EntityRenderers\.register\(ModEntities\.FLAG_SPEAR\.get\(\),\s*FlagSpearEntityRenderer::new\)') {
    throw 'Flag spear entity is not registered with FlagSpearEntityRenderer'
}
if ($clientEventsText -match 'ThrownItemRenderer::new\s*\)\s*;?\s*//\s*flag') { throw 'Old flag spear ThrownItemRenderer registration remains' }
if ($modelTextJson -notmatch 'forge:separate_transforms' -or $modelTextJson -notmatch 'minecraft:item/generated' -or
    $modelTextJson -notmatch 'mysticartifacts:item/flag_spear"' -or $modelTextJson -notmatch 'mysticartifacts:item/flag_spear_handheld') {
    throw 'GUI pixel icon / separate transforms model is broken'
}
if ($modelTextJson -notmatch 'mysticartifacts:thrown' -or $modelTextJson -notmatch 'mysticartifacts:item/flag_spear_thrown') {
    throw 'Static thrown fallback model lost'
}
if ($handheldModelText -notmatch '"parent"\s*:\s*"minecraft:builtin/entity"' -or $handheldModelText -notmatch 'thirdperson_righthand' -or
    $handheldModelText -notmatch 'firstperson_righthand' -or $handheldModelText -notmatch 'thirdperson_lefthand' -or
    $handheldModelText -notmatch 'firstperson_lefthand') {
    throw 'Held model must use builtin/entity custom renderer with both-hand display transforms'
}
if ($thrownModelText -notmatch 'minecraft:item/generated' -or $thrownModelText -notmatch 'mysticartifacts:item/flag_spear_thrown') {
    throw 'Thrown static fallback model is broken'
}
$handheldModel = $handheldModelText | ConvertFrom-Json
$handheldDisplay = $handheldModel.display
# ---- Third-person grip / size constants derived from renderer source ----
if ($itemRendererText -notmatch 'poseStack\.translate\(0\.0D,\s*(-?[0-9.]+)D,\s*0\.0D\)') {
    throw 'FlagSpearItemRenderer grip Y translate missing'
}
$rendererGripOffset = [double]$Matches[1]
if ($itemRendererText -notmatch 'poseStack\.scale\(([0-9.]+)F,\s*([0-9.]+)F,\s*([0-9.]+)F\)') {
    throw 'FlagSpearItemRenderer model scale missing'
}
$rendererModelScale = [double]$Matches[1]
if ([Math]::Abs($rendererGripOffset + 0.58) -gt 0.0001 -or [Math]::Abs($rendererModelScale - 0.42) -gt 0.0001 -or
    [Math]::Abs([double]$Matches[2] - 0.42) -gt 0.0001 -or [Math]::Abs([double]$Matches[3] - 0.42) -gt 0.0001) {
    throw 'Renderer must keep translate(0,-0.58,0) and scale 0.42'
}
$gripModelY = -$rendererGripOffset / $rendererModelScale
Assert-Vector @($gripModelY, 0.0, 0.0) @(1.380952, 0.0, 0.0) 'grip model Y = 0.58/0.42' 0.0001
if ($clothMathText -notmatch 'POLE_BOTTOM_Y\s*=\s*([0-9.]+)D') { throw 'POLE_BOTTOM_Y missing' }
$poleBottomY = [double]$Matches[1]
if ($clothMathText -notmatch 'POLE_TOP_Y\s*=\s*([0-9.]+)D') { throw 'POLE_TOP_Y missing' }
$poleTopY = [double]$Matches[1]
if ($gripModelY -le $poleBottomY -or $gripModelY -ge $poleTopY) { throw "grip y=$gripModelY must lie on pole [$poleBottomY,$poleTopY]" }
if ($modelText -notmatch 'BANNER_ROOT_X\s*=\s*([0-9.]+)F') { throw 'BANNER_ROOT_X missing' }
$bannerRootX = [double]$Matches[1]
if ($clothMathText -notmatch 'BANNER_WIDTH\s*=\s*([0-9.]+)D') { throw 'BANNER_WIDTH missing' }
$bannerWidth = [double]$Matches[1]
# ---- Vanilla 1.20.1 item/handheld sword orientation in arm space ----
# Sword texture is a 16x16 diagonal sprite (hilt bottom-left, tip top-right): model blade axis=(sin45,cos45,0).
$vanillaSwordRotationR = @(0.0, -90.0, 55.0)
$vanillaSwordRotationL = @(0.0, 90.0, -55.0)
# ItemTransform left-hand negation turns L JSON (0,90,-55) into effective (0,-90,55), same as R.
$vanillaSwordLeftEffective = @($vanillaSwordRotationL[0], -$vanillaSwordRotationL[1], -$vanillaSwordRotationL[2])
Assert-Vector $vanillaSwordLeftEffective $vanillaSwordRotationR 'vanilla sword left effective rotation' 0.0001
$vanillaBladeModel = @([Math]::Sin([Math]::PI / 4.0), [Math]::Cos([Math]::PI / 4.0), 0.0)
$vanillaBladeDisplay = Rotate-ItemEuler $vanillaBladeModel $vanillaSwordRotationR
Assert-Vector $vanillaBladeDisplay @(0.0, 0.984808, -0.173648) 'vanilla sword blade in display frame' 0.0001
$vanillaBladeArm = Arm-SpaceDirection $vanillaBladeDisplay
Assert-Vector $vanillaBladeArm @(0.0, 0.173648, -0.984808) 'vanilla sword blade in arm space' 0.0001
# Contrast: literal item +Y is 45 deg off the diagonal blade and lands 35 deg from arm axis.
$vanillaItemUpArm = Arm-SpaceDirection (Rotate-ItemEuler @(0.0, 1.0, 0.0) $vanillaSwordRotationR)
Assert-Vector $vanillaItemUpArm @(0.0, 0.819152, -0.573576) 'vanilla sword item +Y in arm space' 0.0001
$expectedHandTransforms = @{
    'thirdperson_righthand' = @{ rotation = @(-10.0, 0.0, 0.0); translation = @(0.0, 0.0, 0.0); scale = 2.3; left = $false }
    'thirdperson_lefthand' = @{ rotation = @(-10.0, 180.0, 0.0); translation = @(0.0, 0.0, 0.0); scale = 2.3; left = $true }
    'firstperson_righthand' = @{ rotation = @(0.0, -90.0, 25.0); translation = @(0.0, 3.322, -1.549); scale = 1.6; left = $false }
    'firstperson_lefthand' = @{ rotation = @(0.0, 90.0, -25.0); translation = @(0.0, 3.322, -1.549); scale = 1.6; left = $true }
}
foreach ($name in $expectedHandTransforms.Keys) {
    $expected = $expectedHandTransforms[$name]
    $transform = $handheldDisplay.$name
    if ($null -eq $transform) { throw "Missing held display transform: $name" }
    Assert-Vector $transform.rotation $expected.rotation "$name rotation (vanilla handheld, spear head up)" 0.0001
    Assert-Vector $transform.translation $expected.translation "$name grip translation" 0.001
    Assert-Vector $transform.scale @($expected.scale, $expected.scale, $expected.scale) "$name scale must be exactly 2x previous size" 0.0001
    if ($name -like 'thirdperson_*') { Assert-GripAtPalm $transform $name $expected.left $gripModelY $rendererGripOffset $rendererModelScale }
}
foreach ($thirdName in @('thirdperson_righthand', 'thirdperson_lefthand')) {
    $thirdTransform = $handheldDisplay.$thirdName
    $thirdRotation = @([double]$thirdTransform.rotation[0], [double]$thirdTransform.rotation[1], [double]$thirdTransform.rotation[2])
    if ($thirdName -eq 'thirdperson_lefthand') {
        $thirdRotation[1] = -$thirdRotation[1]
        $thirdRotation[2] = -$thirdRotation[2]
    }
    $displayPole = Rotate-ItemEuler @(0.0, 1.0, 0.0) $thirdRotation
    Assert-Vector $displayPole $vanillaBladeDisplay "$thirdName pole display axis must equal vanilla sword blade display axis" 0.0001
    $armSpacePole = Arm-SpaceDirection $displayPole
    Assert-Vector $armSpacePole $vanillaBladeArm "$thirdName pole arm axis must equal vanilla sword blade arm axis" 0.0001
    $armDot = [double]$armSpacePole[1]
    if ([Math]::Abs($armDot - $vanillaBladeArm[1]) -gt 0.0001) { throw "$thirdName arm dot mismatch" }
    # Vanilla blade: 45deg sprite diagonal vs 55deg Z rotation leaves 10deg; dot=sin10=0.173648 (~90deg to arm).
    if ([Math]::Abs($armDot) -gt 0.18) { throw "$thirdName pole must stay near perpendicular to arm local +Y, dot=$armDot" }
    if ($armSpacePole[2] -gt -0.9) { throw "$thirdName pole must point forward (-Z) like vanilla sword blade" }
    $clothDisplay = Rotate-ItemEuler @(1.0, 0.0, 0.0) $thirdRotation
    $clothArm = Arm-SpaceDirection $clothDisplay
    # Right arm pivot is model x=-5 (outward=-X); left arm pivot is x=+5 (outward=+X).
    $expectedClothArm = if ($thirdName -eq 'thirdperson_righthand') { @(-1.0, 0.0, 0.0) } else { @(1.0, 0.0, 0.0) }
    Assert-Vector $clothArm $expectedClothArm "$thirdName flag cloth +X must point outward laterally in arm space" 0.0001
    $bannerTipArm = Arm-SpaceDirection (Rotate-ItemEuler @(($bannerRootX + $bannerWidth), 0.0, 0.0) $thirdRotation)
    if ($expectedClothArm[0] * $bannerTipArm[0] -le 1.0) { throw "$thirdName banner free edge must extend outward >1 block" }
    if ([Math]::Abs($bannerTipArm[1]) -gt 0.0001 -or [Math]::Abs($bannerTipArm[2]) -gt 0.0001) {
        throw "$thirdName banner must stay in the lateral plane"
    }
}
$rightThird = $handheldDisplay.thirdperson_righthand
$leftThird = $handheldDisplay.thirdperson_lefthand
if ([Math]::Abs([double]$rightThird.rotation[0] - [double]$leftThird.rotation[0]) -gt 0.0001 -or
    [Math]::Abs([double]$rightThird.rotation[2] - [double]$leftThird.rotation[2]) -gt 0.0001) {
    throw 'Left/right third-person pitch/roll must match (no skew)'
}
if ([Math]::Abs([double]$rightThird.translation[2] - [double]$leftThird.translation[2]) -gt 0.0001) {
    throw 'Left/right third-person transform must not add z offset'
}
Assert-Vector $handheldDisplay.ground.rotation @(0.0, 0.0, 90.0) 'ground rotation must stay unchanged' 0.0001
Assert-Vector $handheldDisplay.ground.translation @(0.0, 2.0, 0.0) 'ground translation must stay unchanged' 0.0001
Assert-Vector $handheldDisplay.ground.scale @(0.85, 0.85, 0.85) 'ground scale must stay unchanged' 0.0001
Assert-Vector $handheldDisplay.fixed.rotation @(0.0, 0.0, -38.0) 'fixed rotation must stay unchanged' 0.0001
Assert-Vector $handheldDisplay.fixed.translation @(0.0, 0.5, 0.0) 'fixed translation must stay unchanged' 0.0001
Assert-Vector $handheldDisplay.fixed.scale @(0.95, 0.95, 0.95) 'fixed scale must stay unchanged' 0.0001
Assert-Vector $handheldDisplay.head.rotation @(0.0, 0.0, 0.0) 'head rotation must stay unchanged' 0.0001
Assert-Vector $handheldDisplay.head.translation @(0.0, 0.25, 0.0) 'head translation must stay unchanged' 0.0001
Assert-Vector $handheldDisplay.head.scale @(0.9, 0.9, 0.9) 'head scale must stay unchanged' 0.0001
$thrownModel = $thrownModelText | ConvertFrom-Json
Assert-Vector $thrownModel.display.ground.rotation @(0.0, 0.0, -30.0) 'thrown ground rotation must stay unchanged' 0.0001
Assert-Vector $thrownModel.display.ground.translation @(0.0, 1.5, 0.0) 'thrown ground translation must stay unchanged' 0.0001
Assert-Vector $thrownModel.display.ground.scale @(0.55, 0.55, 0.55) 'thrown ground scale must stay unchanged' 0.0001

# ---- 贴图尺寸与内容哈希（原样接入附件，禁止重绘） ----
$expectedTextures = @(
    @('item/flag_spear.png', 16, 16, 'e0c7556dcf05fb46ee8164a69e211e8136acab901ea1d5a241f7a87c2dbdb82f'),
    @('item/flag_spear_held.png', 32, 32, 'eef633fbc6c5b873d0f6ed5e41c506668a4326ae07e22c23bc02a356f8df3ccd'),
    @('item/flag_spear_thrown.png', 32, 32, '17031034268823099934f35a360640ea8838ad02af154fadeff0c6a44e5662b4'),
    @('entity/flag_spear/pole.png', 32, 128, 'edfb6c7ece3c44711f230d5cbde671f3c2f4eaee519c10ce1e4ca0ace64de17d'),
    @('entity/flag_spear/blade.png', 64, 64, '4e69ad07248110f6144652cb8772a637740e724d842919d8a872f2879c022046'),
    @('entity/flag_spear/banner.png', 128, 80, '288f19e0eae4628af36eb63296509324406211a60ce85dffae9621d2601d8731'),
    @('entity/flag_spear/banner_emissive.png', 128, 80, '5ac7fb0c061db20b293ce118072945d199ca29168c371e4cadc5077331191f5f'),
    @('entity/flag_spear/ribbon.png', 64, 16, 'df4da2dc89512b604f2f5909d459d4f7a35c4bfe4e774e8916d31d1ae710f77b'),
    @('effect/flag_spear/slash_red.png', 256, 64, '7ae24f1bdc8cbca6f1df45dc486eae6a55fc54ea452f00ad29a1eb4fe9e1776d'),
    @('effect/flag_spear/slash_gold.png', 256, 64, 'de4a228331ede18f07e84ae2ac7e91b1e06e30783c769384aa8f08c3b4ac0b19'),
    @('effect/flag_spear/slash_core.png', 256, 32, 'be038db110f42973537528c67104fdc96289ebe8515ce1c8cc9fcb88300f6a7c'),
    @('effect/flag_spear/slash_noise.png', 128, 128, '450cc88fb8bd045b6a48dce430a0595c120a3d8f32568b6e22b5f60d1dcd03e5'),
    @('effect/flag_spear/rune_atlas.png', 128, 128, '57916fce1c6a4fbce1633fdc0a09d5bfa4701ac8277dc8b8484f369670c4c5c9'),
    @('effect/flag_spear/sparkle.png', 32, 32, 'f64261882a9a28cdcb2d24452d75b31d413b70c3f58e459bb058de08c5caae33'),
    @('effect/flag_spear/fragment.png', 64, 64, '66375c20a6799b8406dce91e40048a5a94401d791f7d1aa7cbed8e35ac6ded3b'),
    @('effect/flag_spear/ground_wave.png', 128, 32, 'ce8f238342ff9c0e687e73e0d06ed469c4b006e802acda693a1b82ae422b3e8b'),
    @('effect/flag_spear/energy_line.png', 32, 128, '9cb4bbfacf19f1c8e271ef0079c28aca0016e0653402e47ecd92238a89717302')
)
foreach ($entry in $expectedTextures) {
    $texturePath = Join-Path $mainRoot ("resources/assets/mysticartifacts/textures/{0}" -f $entry[0])
    if (-not (Test-Path $texturePath)) { throw "Missing flag spear texture: $($entry[0])" }
    $bytes = [System.IO.File]::ReadAllBytes($texturePath)
    $width = [System.Net.IPAddress]::NetworkToHostOrder([System.BitConverter]::ToInt32($bytes, 16))
    $height = [System.Net.IPAddress]::NetworkToHostOrder([System.BitConverter]::ToInt32($bytes, 20))
    if ($width -ne $entry[1] -or $height -ne $entry[2]) {
        throw "Flag spear texture $($entry[0]) must be $($entry[1])x$($entry[2]), got ${width}x${height}"
    }
    $sha = (Get-FileHash -Algorithm SHA256 -LiteralPath $texturePath).Hash.ToLowerInvariant()
    if ($sha -ne $entry[3]) { throw "Flag spear texture modified/replaced: $($entry[0])" }
}
if ($zhText -notmatch 'item\.mysticartifacts\.flag_spear.*旗枪') { throw 'Missing Chinese flag spear translation' }
if ($enText -notmatch 'item\.mysticartifacts\.flag_spear.*Flag Spear') { throw 'Missing English flag spear translation' }

Write-Output 'flag spear contract: PASS'
