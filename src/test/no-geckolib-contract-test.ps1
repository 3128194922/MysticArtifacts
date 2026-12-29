$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$buildGradle = Get-Content -Raw (Join-Path $repoRoot 'build.gradle')
$gradleProperties = Get-Content -Raw (Join-Path $repoRoot 'gradle.properties')
$modsToml = Get-Content -Raw (Join-Path $repoRoot 'src/main/resources/META-INF/mods.toml')
$javaFiles = Get-ChildItem -LiteralPath (Join-Path $repoRoot 'src/main/java') -Filter '*.java' -Recurse
$javaText = ($javaFiles | ForEach-Object { Get-Content -Raw $_.FullName }) -join "`n"

foreach ($source in @($buildGradle, $gradleProperties, $modsToml)) {
    if ($source -match '(?i)geckolib') {
        throw 'Build or mod metadata still declares GeckoLib'
    }
}
if ($javaText -match 'software\.bernie\.geckolib|\bGeoItem\b|\bGeoModel\b|GeoItemRenderer|GeckoLibUtil|AnimatableInstanceCache') {
    throw 'Production Java still depends on GeckoLib or GeoItem'
}

$deathModel = Get-Content -Raw (Join-Path $repoRoot 'src/main/resources/assets/mysticartifacts/models/item/death_scythe.json') | ConvertFrom-Json
if ($deathModel.parent -ne 'minecraft:item/generated' -or $deathModel.textures.layer0 -ne 'mysticartifacts:item/death_scythe') {
    throw 'Death Scythe is not rendered directly from its flat item texture'
}

$katanaModel = Get-Content -Raw (Join-Path $repoRoot 'src/main/resources/assets/mysticartifacts/models/item/katana.json') | ConvertFrom-Json
$openPredicate = $katanaModel.overrides[0].predicate.PSObject.Properties['mysticartifacts:open']
if ($katanaModel.parent -ne 'minecraft:item/handheld' -or $katanaModel.textures.layer0 -ne 'mysticartifacts:item/katana_sheathed' -or $null -eq $openPredicate -or $openPredicate.Value -ne 1 -or $katanaModel.overrides[0].model -ne 'mysticartifacts:item/katana_open') {
    throw 'Muramasa normal/demon model switch is not defined through vanilla item overrides'
}

$obsoleteAssets = @(
    'src/main/java/com/uniye/mysticartifacts/client/render/DeathScytheRenderer.java',
    'src/main/java/com/uniye/mysticartifacts/client/render/MuramasaRenderer.java',
    'src/main/resources/assets/mysticartifacts/geo/death_scythe.geo.json',
    'src/main/resources/assets/mysticartifacts/geo/muramasa.geo.json',
    'src/main/resources/assets/mysticartifacts/geo/fishing_hat.geo.json',
    'src/main/resources/assets/mysticartifacts/animations/death_scythe.animation.json',
    'src/main/resources/assets/mysticartifacts/animations/muramasa.animation.json',
    'src/main/resources/assets/mysticartifacts/animations/fishing_hat.animation.json',
    'src/main/resources/assets/mysticartifacts/textures/item/muramasa.png',
    'src/main/resources/assets/mysticartifacts/models/item/death_scythe_handheld.json',
    'src/main/resources/assets/mysticartifacts/textures/item/death_scythe_icon.png'
)
foreach ($relativePath in $obsoleteAssets) {
    if (Test-Path -LiteralPath (Join-Path $repoRoot $relativePath)) {
        throw "Obsolete GeckoLib asset remains: $relativePath"
    }
}

$iconPath = Join-Path $repoRoot 'src/main/resources/assets/mysticartifacts/textures/item/death_scythe.png'
$icon = [System.IO.File]::ReadAllBytes($iconPath)
if ($icon.Length -lt 24 -or [System.BitConverter]::ToString($icon[0..7]) -ne '89-50-4E-47-0D-0A-1A-0A') {
    throw 'Death Scythe item texture has an invalid PNG signature'
}
$width = [System.Net.IPAddress]::NetworkToHostOrder([System.BitConverter]::ToInt32($icon, 16))
$height = [System.Net.IPAddress]::NetworkToHostOrder([System.BitConverter]::ToInt32($icon, 20))
if ($width -ne 16 -or $height -ne 16) {
    throw "Death Scythe replacement texture must be 16x16, got ${width}x${height}"
}

Write-Output 'No GeckoLib/GeoItem dependency contract: PASS'
