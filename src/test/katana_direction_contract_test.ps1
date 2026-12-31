$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$rendererPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaSlashRenderer.java'
$circleRendererPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaCircleSlashRenderer.java'
$ghostRendererPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaGhostWaveRenderer.java'
$geometryPath = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/entity/KatanaGhostWaveGeometry.java'

$rendererText = Get-Content -Raw $rendererPath
$circleRendererText = Get-Content -Raw $circleRendererPath
$ghostRendererText = Get-Content -Raw $ghostRendererPath
$geometryText = Get-Content -Raw $geometryPath
$failures = [System.Collections.Generic.List[string]]::new()

foreach ($entry in @(
    @{ Name = 'Katana circle slash'; Text = $circleRendererText }
)) {
    if ($entry.Text -notmatch 'FORWARD_ALIGNMENT_DEGREES\s*=\s*180\.0F' -or
        $entry.Text -notmatch '-\s*90\.0F\s*\+\s*FORWARD_ALIGNMENT_DEGREES') {
        $failures.Add("$($entry.Name) renderer does not align its half-moon with the player's forward direction")
    }
}
if ($rendererText -notmatch 'KatanaGhostWaveRenderer\.render') {
    $failures.Add('Katana slash renderer must delegate dash and ghost slash to the ghost wave renderer')
}
if ($ghostRendererText -notmatch 'getWaveOrientation\(\)') {
    $failures.Add('Ghost wave renderer must use the shared wave orientation')
}
if ($geometryText -notmatch '\(float\) -fx, \(float\) -fy, \(float\) -fz\)') {
    $failures.Add('Ghost wave geometry must map local +Y opposite the flight direction (convex leads, tips trail)')
}
if ($geometryText -notmatch 'new Orientation\(\s*\(float\) rolledRx, \(float\) rolledRy, \(float\) rolledRz,\s*\(float\) rolledFx, \(float\) rolledFy, \(float\) rolledFz,') {
    $failures.Add('Ghost wave geometry must map local +Z to the lateral plane normal and local +X to the vertical in-plane axis')
}
if ($geometryText -notmatch 'baseRight = normalize\(worldUp × forward\)' -or
    $geometryText -notmatch 'baseUp = forward × baseRight') {
    $failures.Add('Ghost wave orientation must build baseRight from worldUp × forward and baseUp from forward × baseRight')
}
if ($geometryText -notmatch 'rolledRx = rx \* cos \+ ux \* sin' -or
    $geometryText -notmatch 'rolledFx = ux \* cos - rx \* sin') {
    $failures.Add('Ghost wave roll must rotate the lateral normal and the vertical in-plane axis around flight direction')
}
if ($geometryText -match '为横翼轴') {
    $failures.Add('Ghost wave geometry still carries the old horizontal-plane (lateral wing) mapping')
}

if ($failures.Count -gt 0) {
    $failures | ForEach-Object { Write-Error $_ }
    exit 1
}

Write-Output 'katana direction contract: PASS'
