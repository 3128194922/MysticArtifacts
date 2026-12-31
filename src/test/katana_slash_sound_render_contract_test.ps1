$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$sounds = Get-Content -Raw (Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/init/ModSounds.java')
$soundsJson = Get-Content -Raw (Join-Path $projectRoot 'main/resources/assets/mysticartifacts/sounds.json')
$muramasa = Get-Content -Raw (Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/item/impl/MuramasaItem.java')
$renderer = Get-Content -Raw (Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaSlashRenderer.java')
$ghostRenderer = Get-Content -Raw (Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts/client/render/KatanaGhostWaveRenderer.java')
$failures = [System.Collections.Generic.List[string]]::new()

if ($sounds -notmatch 'KATANA_SLASH\s*=\s*SOUNDS\.register\("entity\.katana_slash"') {
    $failures.Add('katana slash sound is not registered')
}
if ($soundsJson -notmatch '"entity\.katana_slash"' -or
    $soundsJson -notmatch 'mysticartifacts:katana_slash') {
    $failures.Add('katana slash sound event is missing its sound entry')
}
if ($muramasa -notmatch 'ModSounds\.KATANA_SLASH\.get\(\)' -or
    $muramasa -notmatch 'fireGhostSlash') {
    $failures.Add('ghost slash does not trigger the katana slash sound on the server')
}
if ($renderer -notmatch 'KatanaGhostWaveRenderer\.render') {
    $failures.Add('katana slash renderer does not delegate ghost slash to the ghost wave renderer')
}
if ($ghostRenderer -notmatch 'renderBody' -or
    $ghostRenderer -notmatch 'renderPlane' -or
    $ghostRenderer -notmatch 'renderEdgeLine' -or
    $ghostRenderer -notmatch 'GLOW_ALPHA = 0\.18F' -or
    $ghostRenderer -notmatch 'VISUAL_SURFACE_OFFSET = 0\.003F') {
    $failures.Add('katana ghost wave renderer lacks the zero-thickness body, glow and thin edge line layers')
}
if ($ghostRenderer -match 'TRAIL_|VISUAL_TILT') {
    $failures.Add('katana ghost wave renderer must not keep parallel trails or a fixed visual tilt')
}
$slashOgg = Join-Path $projectRoot 'main/resources/assets/mysticartifacts/sounds/katana_slash.ogg'
if (-not (Test-Path -LiteralPath $slashOgg)) {
    $failures.Add('katana slash sound asset is missing')
}
else {
    $slashHash = (Get-FileHash -LiteralPath $slashOgg -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($slashHash -ne '9cfbcc5d6d7ac27546289977eec4f891d25efe6d565f8df17fc21767f6902c5d') {
        $failures.Add('katana slash sound asset does not match the provided Pressure mix ogg')
    }
}

if ($failures.Count -gt 0) {
    $failures | ForEach-Object { Write-Error $_ }
    exit 1
}

Write-Output 'katana slash sound and render contract: PASS'
