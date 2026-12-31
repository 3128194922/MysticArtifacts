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
$failures = @()

foreach ($check in @(
    @{ Text = $mesh; Name = 'blood arc mesh'; Tokens = @('renderBloodArcLayer', 'segmentAlpha', 'drawSide', 'OUTER_SPIKE') },
    @{ Text = $slash; Name = 'slash renderer'; Tokens = @('STYLE_GHOST', 'KatanaGhostWaveRenderer.render', 'renderBloodArcLayer') },
    @{ Text = $circle; Name = 'circle slash renderer'; Tokens = @('renderCircleBloodArc', 'pulse', 'renderCoreRing') },
    @{ Text = $ghostRenderer; Name = 'ghost wave renderer'; Tokens = @('katana_ghost_wave.png', 'GLOW_SCALE', 'GLOW_ALPHA', 'TRAIL_NEAR_OFFSET', 'TRAIL_FAR_OFFSET', 'renderBody', 'renderPlane', 'debugGhostWave') },
    @{ Text = $ghostMesh; Name = 'ghost wave mesh'; Tokens = @('BODY_VERTICES', 'renderBody', 'renderPlane', 'renderDebugLines') }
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

if ($failures.Count -gt 0) {
    $failures | ForEach-Object { Write-Error $_ }
    exit 1
}

Write-Output 'katana art direction contract: PASS'
