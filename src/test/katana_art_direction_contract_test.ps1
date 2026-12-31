$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$meshPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaSlashMesh.java'
$slashPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaSlashRenderer.java'
$circlePath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaCircleSlashRenderer.java'
$ghostRendererPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaGhostWaveRenderer.java'
$ghostMeshPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaGhostWaveMesh.java'
$texturePath = Join-Path $projectRoot 'main/resources/assets/mysticartifacts/textures/entity/katana_slash.png'
$mesh = Get-Content -Raw $meshPath
$slash = Get-Content -Raw $slashPath
$circle = Get-Content -Raw $circlePath
$ghostRenderer = Get-Content -Raw $ghostRendererPath
$ghostMesh = Get-Content -Raw $ghostMeshPath
$geometryPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/entity/KatanaGhostWaveGeometry.java'
$geometryTestPath = Join-Path $projectRoot 'test/java/com/uniye/mysticartifacts/entity/KatanaGhostWaveGeometryTest.java'
$geometry = Get-Content -Raw $geometryPath
$geometryTest = Get-Content -Raw $geometryTestPath
$failures = @()

foreach ($check in @(
    @{ Text = $mesh; Name = 'blood arc mesh'; Tokens = @('renderBloodArcLayer', 'segmentAlpha', 'drawSide', 'OUTER_SPIKE') },
    @{ Text = $slash; Name = 'slash renderer'; Tokens = @('STYLE_DASH', 'STYLE_GHOST', 'KatanaGhostWaveRenderer.render') },
    @{ Text = $circle; Name = 'circle slash renderer'; Tokens = @('renderCircleBloodArc', 'pulse', 'renderCoreRing') },
    @{ Text = $ghostRenderer; Name = 'ghost wave renderer'; Tokens = @('katana_ghost_wave.png', 'GLOW_SCALE', 'GLOW_ALPHA', 'VISUAL_SURFACE_OFFSET', 'renderBody', 'renderPlane', 'renderEdgeLine', 'debugGhostWave') },
    @{ Text = $ghostMesh; Name = 'ghost wave mesh'; Tokens = @('PLANE_VERTICES', 'EDGE_VERTICES', 'renderBody', 'renderPlane', 'renderEdgeLine', 'renderDebugLines') }
)) {
    foreach ($token in $check.Tokens) {
        if ($check.Text -notlike "*$token*") {
            $failures += "$($check.Name) is missing visual token: $token"
        }
    }
}

if ($ghostRenderer -match '0xFF0000') {
    $failures += 'ghost wave renderer must not tint the textured body with pure red 0xFF0000'
}

if (-not (Test-Path -LiteralPath $texturePath)) {
    $failures += 'katana slash texture is missing'
} else {
    Add-Type -AssemblyName System.Drawing
    $bitmap = [System.Drawing.Bitmap]::FromFile((Resolve-Path -LiteralPath $texturePath))
    try {
        if ($bitmap.Width -ne 64 -or $bitmap.Height -ne 64) {
            $failures += "katana slash texture must remain 64x64, got $($bitmap.Width)x$($bitmap.Height)"
        }
        $transparentPixels = 0
        for ($x = 0; $x -lt $bitmap.Width; $x++) {
            for ($y = 0; $y -lt $bitmap.Height; $y++) {
                if ($bitmap.GetPixel($x, $y).A -lt 255) { $transparentPixels++ }
            }
        }
        if ($transparentPixels -lt 64) {
            $failures += 'katana slash texture must retain a transparent fade area'
        }
    } finally {
        $bitmap.Dispose()
    }
}

# 新姿态：月牙平面竖直且包含飞行轴；轴向只见薄线（视觉厚度 0 + 0.02 刃线），侧向见完整月牙面
foreach ($token in @('crescent width spans vertically', 'crescent height spans along flight axis',
        'collision thickness lies along lateral normal', 'tips should spread vertically along local +X',
        'convex apex must point along flight direction', 'tips should trail behind flight direction')) {
    if ($geometryTest -notlike "*$token*") {
        $failures += "ghost wave geometry test missing art-direction assertion: $token"
    }
}
if ($geometry -notmatch 'VISUAL_THICKNESS = 0\.0F' -or $geometry -notmatch 'VISUAL_EDGE_HALF_WIDTH = 0\.01F') {
    $failures += 'ghost wave must keep zero visual thickness with extremely thin edge compensation'
}
if ($geometry -like '*横翼轴*') {
    $failures += 'ghost wave geometry must not keep the old horizontal-plane lateral-wing mapping'
}

if ($failures.Count -gt 0) {
    $failures | ForEach-Object { Write-Error $_ }
    exit 1
}

Write-Output 'katana art direction contract: PASS'
