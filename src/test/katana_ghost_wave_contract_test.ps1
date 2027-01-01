$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$ghostRendererPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaGhostWaveRenderer.java'
$ghostMeshPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaGhostWaveMesh.java'
$geometryPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/entity/KatanaGhostWaveGeometry.java'
$entityPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/entity/KatanaSlashEntity.java'
$oldRendererPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaSlashRenderer.java'
$entitiesPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/init/ModEntities.java'
$texturePath = Join-Path $projectRoot 'main/resources/assets/mysticartifacts/textures/entity/katana_ghost_wave.png'
$oldTexturePath = Join-Path $projectRoot 'main/resources/assets/mysticartifacts/textures/entity/katana_slash.png'
$geometryTestPath = Join-Path $projectRoot 'test/java/com/uniye/mysticartifacts/entity/KatanaGhostWaveGeometryTest.java'

$failures = [System.Collections.Generic.List[string]]::new()

foreach ($path in @($ghostRendererPath, $ghostMeshPath, $geometryPath, $entityPath, $texturePath, $geometryTestPath)) {
    if (-not (Test-Path -LiteralPath $path)) {
        $failures.Add("missing required file: $path")
    }
}
if ($failures.Count -gt 0) {
    $failures | ForEach-Object { Write-Error $_ }
    exit 1
}

$ghostRenderer = Get-Content -Raw $ghostRendererPath
$ghostMesh = Get-Content -Raw $ghostMeshPath
$geometry = Get-Content -Raw $geometryPath
$entity = Get-Content -Raw $entityPath
$oldRenderer = Get-Content -Raw $oldRendererPath
$entities = Get-Content -Raw $entitiesPath
$geometryTest = Get-Content -Raw $geometryTestPath

# 公共几何：common 侧、无客户端依赖、固定尺寸与分段
if ($geometry -match 'net\.minecraft\.client|com\.mojang\.blaze3d') {
    $failures.Add('KatanaGhostWaveGeometry must stay on the common side without client imports')
}
foreach ($token in @('WIDTH = 3.2F', 'HEIGHT = 1.6F', 'THICKNESS = 0.32F', 'SEGMENTS = 24',
        'VISUAL_THICKNESS = 0.0F', 'VISUAL_EDGE_HALF_WIDTH = 0.01F',
        'findClearSpawnDistance(', 'overlapsBoxes(',
        'sweepSegmentsVsBox(', 'sweepSegmentsVsBoxes(', 'orientation(', 'sweptBounds(',
        'coreSweptBounds(', 'sweepCoreVsBox(', 'sweepCoreVsBoxes(', 'CORE_RADIUS', 'CORE_FORWARD_OFFSET')) {
    if ($geometry -notlike "*$token*") {
        $failures.Add("KatanaGhostWaveGeometry missing token: $token")
    }
}

# 实体：同步方向/滚转、持久化、方块体素碰撞、宽阶段单次查询、动态包围盒
foreach ($token in @('WAVE_DIR_X', 'WAVE_DIR_Y', 'WAVE_DIR_Z', 'GHOST_ROLL_RANGE_DEGREES = 35.0F',
        'GHOST_SPEED = 2.5D', 'super.tick()', 'setDeltaMovement(motion)', 'GHOST_LIFETIME_TICKS = 60', 'GHOST_TRAVEL_TICKS',
        'setWaveDirection(dashVector.x', 'getWaveOrientation()',
        'super.readAdditionalSaveData(tag)', 'super.addAdditionalSaveData(tag)',
        'HitTargets', 'WaveDirX', 'getCollisionShape(', 'getChunkSource().hasChunk(',
        'makeBoundingBox()', 'sweepSegmentsVsBox(', 'getEntitiesOfClass(LivingEntity.class, broadPhase',
        'GHOST_FADE_TICKS = 6', 'FADE_AGE', 'setFadeAge(', 'isFading()', 'getFadeAlpha(',
        'enterGhostFade(', 'findClearSpawnDistance(', 'collectBlockBoxes(',
        'GHOST_SPAWN_CLEARANCE_STEP = 0.1D')) {
    if ($entity -notlike "*$token*") {
        $failures.Add("KatanaSlashEntity missing token: $token")
    }
}
if ($entity -like '*setDeltaMovement(Vec3.ZERO)*') {
    $failures.Add('KatanaSlashEntity must not zero velocity with setDeltaMovement(Vec3.ZERO)')
}
if ($entity -match 'tEntity\s*>\s*blockHitT') {
    $failures.Add('KatanaSlashEntity must prioritize block collision on equal hit time')
}
if ($entity -notmatch 'tEntity >= blockHitT') {
    $failures.Add('KatanaSlashEntity must skip entity hits at or after block hit time')
}
if ($entity -match 'new ClipContext\(this\.position\(\)') {
    $failures.Add('KatanaSlashEntity still uses center-only ClipContext for ghost block collision')
}
if ($entity -notmatch 'GHOST_ROLL_RANGE_DEGREES' -or $entity -match 'createGhostSlash[\s\S]*?random\.nextFloat\(\) - 0\.5F') {
    $failures.Add('Ghost slash must not randomize launch yaw/pitch; only roll is random in [-35, 35]')
}

if ($entity -match 'if \(!serverSide\) \{[^}]*discard\(') {
    $failures.Add('Client-side ghost wave tick must not discard before the server removes it')
}
foreach ($token in @('GHOST_FADE_TICKS = 6', 'setFadeAge(', 'isFading()', 'getFadeAlpha(',
        'enterGhostFade(', 'findClearSpawnDistance(', 'collectBlockBoxes(',
        'GHOST_SPAWN_CLEARANCE_STEP = 0.1D')) {
    if ($entity -notlike "*$token*") {
        $failures.Add("KatanaSlashEntity missing lifecycle token: $token")
    }
}
if ($entity -notmatch 'if \(isFading\(\)\)') {
    $failures.Add('KatanaSlashEntity must stop movement and damage during visual fade')
}
if ($entity -notmatch 'if \(blockHitT <= 1\.0F\)[\s\S]{0,600}?enterGhostFade\(\)') {
    $failures.Add('Block impact must enter visual-only fade instead of instant discard')
}
if ($entity -notmatch 'if \(this\.tickCount >= GHOST_TRAVEL_TICKS\) \{\s*enterGhostFade\(\)') {
    $failures.Add('3s lifetime end must enter visual-only fade instead of instant discard')
}
if ($entity -match 'rangeCapped|distanceTravelled >= range|effectiveGhostRange|KatanaGhostSlashRange') {
    $failures.Add('Ghost slash must not limit travel by configured range after distance limit removal')
}
if ($entity -match 'if \(blockHitT <= 1\.0F\)[\s\S]{0,600}?this\.discard\(\)') {
    $failures.Add('Block impact must not immediately discard the ghost wave')
}
if ($entity -notmatch 'findClearSpawnDistance\(') {
    $failures.Add('KatanaSlashEntity must resolve spawn clearance with the shared crescent geometry')
}

# 渲染：新贴图、白顶点色、零厚度平面+极细刃线、距离简化、调试轮廓
foreach ($token in @('katana_ghost_wave.png', 'renderBody(', 'renderPlane(', 'renderEdgeLine(',
        'GLOW_SCALE = 1.06F', 'GLOW_ALPHA = 0.18F', 'VISUAL_SURFACE_OFFSET = 0.003F',
        'double normalX = orientation.fx;', 'double normalY = orientation.fy;',
        'double normalZ = orientation.fz;',
        'double facing = dx * normalX + dy * normalY + dz * normalZ',
        'poseStack.translate(0.0D, 0.0D, side * VISUAL_SURFACE_OFFSET)',
        'getFadeAlpha(partialTicks)',
        'getBaseSize()', 'FAR_EFFECT_DISTANCE_SQR', 'debugGhostWave', 'renderDebugLines(')) {
    if ($ghostRenderer -notlike "*$token*") {
        $failures.Add("KatanaGhostWaveRenderer missing token: $token")
    }
}

# 需求1/2：取消固定视觉倾角、立体侧壁与多条平行尾迹，平面直接跟随真实朝向。
foreach ($forbidden in @('VISUAL_TILT', 'TILTED_NORMAL', 'Axis.XP', 'rotationDegrees',
        'TRAIL_NEAR', 'TRAIL_FAR', 'backOffset', 'renderTrail(')) {
    if ($ghostRenderer -like "*$forbidden*") {
        $failures.Add("KatanaGhostWaveRenderer still contains forbidden visual token: $forbidden")
    }
}
if ($ghostRenderer -notmatch 'double facing = dx \* normalX \+ dy \* normalY \+ dz \* normalZ') {
    $failures.Add('Ghost wave glow facing must be judged against the real crescent plane normal')
}
if ($ghostRenderer -notmatch 'poseStack\.translate\(0\.0D, 0\.0D, side \* VISUAL_SURFACE_OFFSET\);\s*poseStack\.scale\(GLOW_SCALE, GLOW_SCALE, 1\.0F\);\s*KatanaGhostWaveMesh\.renderPlane\(') {
    $failures.Add('Ghost wave glow must offset along the real local normal and scale once inside the true plane')
}
if ($ghostRenderer -notmatch 'KatanaGhostWaveMesh\.renderEdgeLine\(poseStack, buffer\.getBuffer\(ADDITIVE_TYPE\)') {
    $failures.Add('Ghost wave renderer must draw the thin edge visibility compensation line')
}
if ($ghostRenderer -notmatch 'double normalX = orientation\.fx;\s*double normalY = orientation\.fy;\s*double normalZ = orientation\.fz;') {
    $failures.Add('Ghost wave glow facing must use the true world plane normal')
}
# 调试碰撞轮廓：继续使用未倾斜的真实几何，不叠加视觉倾斜
$debugBlock = [regex]::Match($ghostRenderer, 'if \(debugOutlines\) \{[\s\S]*?poseStack\.popPose\(\);\s*\}')
if (-not $debugBlock.Success) {
    $failures.Add('KatanaGhostWaveRenderer debug outline block was not found')
} elseif ($debugBlock.Value -match 'VISUAL_TILT|rotationDegrees|mulPose') {
    $failures.Add('Ghost wave debug collision outlines must keep true untilted geometry')
}
if ($ghostRenderer -match 'setWaveDirection\(|setDeltaMovement\(|sweepSegmentsVsBox') {
    $failures.Add('KatanaGhostWaveRenderer must not alter shared collision geometry, speed or flight direction')
}
if ($oldRenderer -notmatch 'KatanaGhostWaveRenderer\.render' -or $oldRenderer -match 'renderBloodArcLayer') {
    $failures.Add('KatanaSlashRenderer must render both dash and ghost styles with the ghost wave crescent visual')
}
if ($ghostRenderer -match '0xFF0000') {
    $failures.Add('Ghost wave body must keep texture colors (white vertex color), not tint 0xFF0000')
}
if ($ghostRenderer -match 'billboard|Billboard') {
    $failures.Add('Ghost wave must not billboard toward the camera')
}
if ($oldRenderer -match 'renderAfterimages|renderEchoArc') {
    $failures.Add('Old ghost afterimage/echo arc path must be removed from KatanaSlashRenderer')
}
if ($ghostRenderer -match '135\.0F') {
    $failures.Add('Ghost wave must not rotate 135 degrees over its lifetime')
}
if ($ghostMesh -notmatch 'PLANE_VERTICES' -or $ghostMesh -notmatch 'EDGE_VERTICES' -or
    $ghostMesh -notmatch 'DEBUG_LINES' -or $ghostMesh -notmatch 'buildPlane\(\)' -or
    $ghostMesh -notmatch 'buildEdgeLine\(\)') {
    $failures.Add('KatanaGhostWaveMesh must precompute single-plane, edge-line and debug geometry once')
}
if ($ghostMesh -notmatch 'renderBody' -or $ghostMesh -notmatch 'renderPlane' -or
    $ghostMesh -notmatch 'renderEdgeLine' -or $ghostMesh -notmatch 'renderDebugLines') {
    $failures.Add('KatanaGhostWaveMesh is missing layered render entry points')
}
if ($ghostMesh -match 'HALF_THICKNESS|RIM_U|RIM_OUTER_V|RIM_INNER_V|addOuterRim|addInnerRim|addEndCap|addBackQuad') {
    $failures.Add('KatanaGhostWaveMesh must not build solid thickness, side walls, rims or end caps')
}
if ($ghostMesh -notmatch 'x0, outer0, 0\.0F' -or $ghostMesh -notmatch 'x1, inner1, 0\.0F') {
    $failures.Add('Ghost wave body must be a single zero-thickness plane at z=0')
}
if ($ghostMesh -notmatch 'VISUAL_EDGE_HALF_WIDTH') {
    $failures.Add('Ghost wave edge line must use the narrow VISUAL_EDGE_HALF_WIDTH compensation')
}
$renderTypesText = Get-Content -Raw (Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaRenderTypes.java')
if ($renderTypesText -notmatch 'ghostBody[\s\S]*?setCullState\(NO_CULL\)') {
    $failures.Add('Ghost wave body render type must enable NO_CULL for a single double-sided plane')
}
if ($geometry -notmatch 'VISUAL_THICKNESS = 0\.0F') {
    $failures.Add('KatanaGhostWaveGeometry must declare zero visual thickness')
}
if ($geometry -notmatch 'VISUAL_EDGE_HALF_WIDTH = 0\.01F') {
    $failures.Add('KatanaGhostWaveGeometry must declare an extremely thin edge visibility width')
}
# ModEntities 的 4x4 注册供 STYLE_DASH 使用，不允许改动
if ($entities -notmatch 'KATANA_SLASH[\s\S]*?\.sized\(4\.0F, 4\.0F\)') {
    $failures.Add('ModEntities KATANA_SLASH registration size must remain 4x4 for STYLE_DASH')
}

# 贴图规格：128x64 RGBA、透明背景、左右对称、含暗红/鲜红/淡粉白层次
Add-Type -AssemblyName System.Drawing
if (-not (Test-Path -LiteralPath $texturePath)) {
    $failures.Add('katana_ghost_wave.png is missing')
} else {
    $bitmap = [System.Drawing.Bitmap]::FromFile((Resolve-Path -LiteralPath $texturePath))
    try {
        if ($bitmap.Width -ne 128 -or $bitmap.Height -ne 64) {
            $failures.Add("katana_ghost_wave.png must be 128x64, got $($bitmap.Width)x$($bitmap.Height)")
        }
        $transparent = 0
        $opaque = 0
        $darkRed = 0
        $brightRed = 0
        $whiteCore = 0
        $asymmetric = 0
        for ($y = 0; $y -lt $bitmap.Height; $y++) {
            for ($x = 0; $x -lt $bitmap.Width; $x++) {
                $pixel = $bitmap.GetPixel($x, $y)
                $mirror = $bitmap.GetPixel($bitmap.Width - 1 - $x, $y)
                if (($pixel.A -gt 0) -ne ($mirror.A -gt 0)) {
                    $asymmetric++
                }
                if ($pixel.A -eq 0) {
                    $transparent++
                    continue
                }
                $opaque++
                if ($pixel.A -lt 255) {
                    continue
                }
                if ($pixel.R -gt 170 -and $pixel.G -lt 90 -and $pixel.B -lt 100) { $brightRed++ }
                if ($pixel.R -lt 130 -and $pixel.G -lt 70 -and $pixel.B -lt 80) { $darkRed++ }
                if ($pixel.R -gt 200 -and $pixel.G -gt 170 -and $pixel.B -gt 170) { $whiteCore++ }
            }
        }
        if ($transparent -lt 1000 -or $opaque -lt 500) {
            $failures.Add("katana_ghost_wave.png must have transparent background and crescent body (transparent=$transparent opaque=$opaque)")
        }
        if ($asymmetric -ne 0) {
            $failures.Add("katana_ghost_wave.png must be horizontally symmetric, asymmetric pixels=$asymmetric")
        }
        if ($darkRed -eq 0 -or $brightRed -eq 0 -or $whiteCore -eq 0) {
            $failures.Add("katana_ghost_wave.png must keep dark-red outline, bright-red blade and pale-white core (dark=$darkRed bright=$brightRed white=$whiteCore)")
        }
    } finally {
        $bitmap.Dispose()
    }
}
if (-not (Test-Path -LiteralPath $oldTexturePath)) {
    $failures.Add('katana_slash.png must remain untouched for dash and circle slash')
} else {
    $oldBitmap = [System.Drawing.Bitmap]::FromFile((Resolve-Path -LiteralPath $oldTexturePath))
    try {
        if ($oldBitmap.Width -ne 64 -or $oldBitmap.Height -ne 64) {
            $failures.Add('katana_slash.png must remain 64x64 for dash and circle slash')
        }
    } finally {
        $oldBitmap.Dispose()
    }
}

# 几何单元测试覆盖 15 项要求里的纯几何项
foreach ($token in @('testFrontCenterBladeHits', 'testConcaveCavityMisses', 'testTipsHit', 'testOutsideMisses',
        'testRollChangesCollision', 'testConvexLeadsAndFollowsAim', 'testVerticalAndNearVerticalNoNaN',
        'testHighSpeedSweep', 'testWallBeforeAndBehindTarget', 'testCrescentEdgeHitsWallAndCavityPasses',
        'testNonFullBlockShapeBoxes',
        'testVisualGeometryConstants', 'testOrientationMapping', 'testGroundTargetHitFromEyeLevel',
        'testStandingOnGroundSpawnClear',
        'testSpawnClearanceAgainstWallAndGround', 'testSpawnClearanceUpDownAndSlopes',
        'testCoreBlockingIgnoresTerrainWingGraze', 'testCoreBlockingStopsAtWallsAndObstacles')) {
    if ($geometryTest -notlike "*$token*") {
        $failures.Add("KatanaGhostWaveGeometryTest missing test: $token")
    }
}

# 姿态平面返工：局部 +X 竖直、局部 +Z 水平侧向法线；站立地面出生不重叠且命中 0.9 高地面目标
foreach ($token in @('crescent width spans vertically', 'crescent height spans along flight axis',
        'collision thickness lies along lateral normal', 'standing eye-level spawn must be clear near d=1.0',
        'ground pig 0.9 high must be hit once in sweep')) {
    if ($geometryTest -notlike "*$token*") {
        $failures.Add("KatanaGhostWaveGeometryTest missing new-mapping assertion: $token")
    }
}
if ($geometry -notmatch '月牙平面由局部 \+X 与局部 \+Y 张成，始终包含飞行轴') {
    $failures.Add('KatanaGhostWaveGeometry must document that the crescent plane contains the flight axis')
}
if ($geometry -notmatch 'rolledRx 为法线（局部 \+Z），rolledFx 为平面内竖直轴（局部 \+X）') {
    $failures.Add('KatanaGhostWaveGeometry must map local +Z to plane normal and local +X to vertical in-plane axis')
}

if ($failures.Count -gt 0) {
    $failures | ForEach-Object { Write-Error $_ }
    exit 1
}

Write-Output 'katana ghost wave contract: PASS'
