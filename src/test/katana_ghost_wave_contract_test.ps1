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
        'sweepSegmentsVsBox(', 'sweepSegmentsVsBoxes(', 'orientation(', 'sweptBounds(', 'effectiveGhostRange(')) {
    if ($geometry -notlike "*$token*") {
        $failures.Add("KatanaGhostWaveGeometry missing token: $token")
    }
}

# 实体：同步方向/滚转、持久化、方块体素碰撞、宽阶段单次查询、动态包围盒
foreach ($token in @('WAVE_DIR_X', 'WAVE_DIR_Y', 'WAVE_DIR_Z', 'GHOST_ROLL_RANGE_DEGREES = 35.0F',
        'GHOST_SPEED = 2.5D', 'super.tick()', 'setDeltaMovement(motion)', 'rangeCapped', 'remaining / stepLength',
        'setWaveDirection(dashVector.x', 'getWaveOrientation()',
        'super.readAdditionalSaveData(tag)', 'super.addAdditionalSaveData(tag)',
        'HitTargets', 'WaveDirX', 'getCollisionShape(', 'getChunkSource().hasChunk(',
        'makeBoundingBox()', 'sweepSegmentsVsBox(', 'getEntitiesOfClass(LivingEntity.class, broadPhase')) {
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

# 渲染：新贴图、白顶点色、三层视觉、距离简化、调试轮廓
foreach ($token in @('katana_ghost_wave.png', 'renderBody(', 'renderPlane(',
        'GLOW_SCALE = 1.06F', 'GLOW_ALPHA = 0.18F', 'TRAIL_NEAR_OFFSET = 0.28F',
        'TRAIL_NEAR_ALPHA = 0.22F', 'TRAIL_FAR_OFFSET = 0.65F', 'TRAIL_FAR_ALPHA = 0.09F',
        'VISUAL_TILT_X_DEGREES = -30.0F',
        'TILTED_NORMAL_Y = -(float) Math.sin(VISUAL_TILT_X_RADIANS)',
        'TILTED_NORMAL_Z = (float) Math.cos(VISUAL_TILT_X_RADIANS)',
        'Axis.XP.rotationDegrees(VISUAL_TILT_X_DEGREES)',
        'translate(normalOffsetX, normalOffsetY, normalOffsetZ)',
        'translate(normalOffsetX, backOffset + normalOffsetY, normalOffsetZ)',
        'double facing = dx * normalX + dy * normalY + dz * normalZ',
        'getBaseSize()', 'FAR_EFFECT_DISTANCE_SQR', 'debugGhostWave', 'renderDebugLines(')) {
    if ($ghostRenderer -notlike "*$token*") {
        $failures.Add("KatanaGhostWaveRenderer missing token: $token")
    }
}

# 视觉倾斜：仅渲染层约 30 度局部 X 负角；月牙、辉光、尾迹各自绕中心同倾角
if ($ghostRenderer -notmatch 'VISUAL_TILT_X_DEGREES\s*=\s*-30\.0F') {
    $failures.Add('Ghost wave visual tilt must be a fixed -30 degrees around local X')
}
$tiltRotationPattern = 'Axis\.XP\.rotationDegrees\(VISUAL_TILT_X_DEGREES\)'
$tiltRotationCount = [regex]::Matches($ghostRenderer, $tiltRotationPattern).Count
if ($tiltRotationCount -ne 3) {
    $failures.Add("Ghost wave body, glow and trail must each apply the visual tilt exactly once, found $tiltRotationCount")
}
if ($ghostRenderer -notmatch 'poseStack\.mulPose\(Axis\.XP\.rotationDegrees\(VISUAL_TILT_X_DEGREES\)\);\s*KatanaGhostWaveMesh\.renderBody\(') {
    $failures.Add('Ghost wave body must be rendered under the local X visual tilt')
}
if ($ghostRenderer -notmatch 'poseStack\.translate\(normalOffsetX, normalOffsetY, normalOffsetZ\);\s*poseStack\.mulPose\(Axis\.XP\.rotationDegrees\(VISUAL_TILT_X_DEGREES\)\);\s*poseStack\.scale\(GLOW_SCALE, GLOW_SCALE, 1\.0F\);\s*KatanaGhostWaveMesh\.renderPlane\(') {
    $failures.Add('Ghost wave glow must rotate around its own center with the same visual tilt and scale within the tilted plane')
}
if ($ghostRenderer -notmatch 'poseStack\.translate\(normalOffsetX, backOffset \+ normalOffsetY, normalOffsetZ\);\s*poseStack\.mulPose\(Axis\.XP\.rotationDegrees\(VISUAL_TILT_X_DEGREES\)\);\s*poseStack\.scale\(scale, scale, 1\.0F\);\s*KatanaGhostWaveMesh\.renderPlane\(') {
    $failures.Add('Ghost wave trail must rotate around its own center while keeping backOffset along original +Y and scale within the tilted plane')
}

# 辉光可见面：使用倾斜后的月牙法线判断镜头侧，而不是未倾斜的 orientation.forward
if ($ghostRenderer -notmatch 'double normalX = orientation\.ux \* TILTED_NORMAL_Y \+ orientation\.fx \* TILTED_NORMAL_Z;\s*double normalY = orientation\.uy \* TILTED_NORMAL_Y \+ orientation\.fy \* TILTED_NORMAL_Z;\s*double normalZ = orientation\.uz \* TILTED_NORMAL_Y \+ orientation\.fz \* TILTED_NORMAL_Z;\s*double facing = dx \* normalX \+ dy \* normalY \+ dz \* normalZ;') {
    $failures.Add('Ghost wave glow facing must be judged against the tilted crescent normal')
}
if ($ghostRenderer -match 'double facing = dx \* orientation\.fx \+ dy \* orientation\.fy \+ dz \* orientation\.fz') {
    $failures.Add('Ghost wave glow still judges facing with the untilted forward axis')
}
if ($ghostRenderer -notmatch 'double normalOffsetX = 0\.0D;\s*double normalOffsetY = TILTED_NORMAL_Y \* side \* SIDE_SURFACE_OFFSET;\s*double normalOffsetZ = TILTED_NORMAL_Z \* side \* SIDE_SURFACE_OFFSET;') {
    $failures.Add('Ghost wave additive layers must offset along the local tilted normal in pose space; world normal is only for facing')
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
if ($oldRenderer -match 'renderAfterimages|renderEchoArc') {
    $failures.Add('Old ghost afterimage/echo arc path must be removed from KatanaSlashRenderer')
}
if ($ghostRenderer -match '135\.0F') {
    $failures.Add('Ghost wave must not rotate 135 degrees over its lifetime')
}
if ($ghostMesh -notmatch 'BODY_VERTICES' -or $ghostMesh -notmatch 'DEBUG_LINES' -or
    $ghostMesh -notmatch 'buildBody\(\)') {
    $failures.Add('KatanaGhostWaveMesh must precompute body/plane/debug geometry once')
}
if ($ghostMesh -notmatch 'renderBody' -or $ghostMesh -notmatch 'renderPlane' -or $ghostMesh -notmatch 'renderDebugLines') {
    $failures.Add('KatanaGhostWaveMesh is missing layered render entry points')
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
        'testNonFullBlockShapeBoxes', 'testRangeConfigurationHelper')) {
    if ($geometryTest -notlike "*$token*") {
        $failures.Add("KatanaGhostWaveGeometryTest missing test: $token")
    }
}

if ($failures.Count -gt 0) {
    $failures | ForEach-Object { Write-Error $_ }
    exit 1
}

Write-Output 'katana ghost wave contract: PASS'
