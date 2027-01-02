$ErrorActionPreference = 'Stop'

$repoRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$assetRoot = Join-Path $repoRoot 'src/main/resources/assets/mysticartifacts'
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

function Read-ItemModel([string]$name) {
    Get-Content -Raw (Join-Path $assetRoot "models/item/$name.json") | ConvertFrom-Json
}

function Assert-WeaponTextures($held, $gui, [string]$texture, [int]$heldSize) {
    if ($held.parent -ne 'mysticartifacts:item/weapon_handheld' -or $held.textures.layer0 -ne "mysticartifacts:item/${texture}_held" -or
        $gui.parent -ne 'minecraft:item/generated' -or $gui.textures.layer0 -ne "mysticartifacts:item/$texture") {
        throw "Incorrect held or GUI model for $texture"
    }
    foreach ($entry in @{ $texture = 16; "${texture}_held" = $heldSize }.GetEnumerator()) {
        $path = Join-Path $assetRoot "textures/item/$($entry.Key).png"
        $bytes = [System.IO.File]::ReadAllBytes($path)
        if ($bytes.Length -lt 24 -or [System.BitConverter]::ToString($bytes[0..7]) -ne '89-50-4E-47-0D-0A-1A-0A') {
            throw "Invalid item PNG: $path"
        }
        $width = [System.Net.IPAddress]::NetworkToHostOrder([System.BitConverter]::ToInt32($bytes, 16))
        $height = [System.Net.IPAddress]::NetworkToHostOrder([System.BitConverter]::ToInt32($bytes, 20))
        if ($width -ne $entry.Value -or $height -ne $entry.Value) {
            throw "Unexpected item PNG dimensions ($width x $height): $path"
        }
    }
}

$deathModel = Read-ItemModel 'death_scythe'
$flagModel = Read-ItemModel 'flag_spear'
$flagHandheldModel = Read-ItemModel 'flag_spear_handheld'
$flagThrownModel = Read-ItemModel 'flag_spear_thrown'
$katanaModel = Read-ItemModel 'blood_demon_sword'
$katanaOpenModel = Read-ItemModel 'katana_open'
$katanaSheathedGui = Read-ItemModel 'katana_sheathed'
foreach ($model in @($deathModel, $flagModel, $katanaModel, $katanaOpenModel)) {
    if ($model.loader -ne 'forge:separate_transforms') {
        throw 'Weapon model must split held and GUI perspectives'
    }
}
Assert-WeaponTextures $deathModel.base $deathModel.perspectives.gui 'death_scythe' 64
if ($flagHandheldModel.parent -ne 'minecraft:builtin/entity' -or $flagModel.perspectives.gui.textures.layer0 -ne 'mysticartifacts:item/flag_spear') { throw 'Flag spear must use builtin/entity custom renderer with vanilla pixel GUI icon' }
Assert-WeaponTextures $katanaModel.base $katanaSheathedGui 'katana_sheathed' 32
Assert-WeaponTextures $katanaOpenModel.base $katanaOpenModel.perspectives.gui 'katana' 32

$flagEvents = Get-Content -Raw (Join-Path $repoRoot 'src/main/java/com/uniye/mysticartifacts/client/ClientModEvents.java')
$thrownPredicate = $flagModel.overrides[0].predicate.PSObject.Properties['mysticartifacts:thrown']
if ($flagModel.base.parent -ne 'mysticartifacts:item/flag_spear_handheld' -or $null -eq $thrownPredicate -or $thrownPredicate.Value -ne 1 -or $flagModel.overrides[0].model -ne 'mysticartifacts:item/flag_spear_thrown' -or $flagThrownModel.parent -ne 'minecraft:item/generated' -or $flagEvents -notmatch 'FlagSpearEntityRenderer::new') {
    throw 'Flag spear does not use vanilla models and custom FlagSpearEntityRenderer'
}

$openPredicate = $katanaModel.overrides[0].predicate.PSObject.Properties['mysticartifacts:open']
if ($katanaModel.perspectives.gui.parent -ne 'mysticartifacts:item/katana_sheathed' -or $null -eq $openPredicate -or $openPredicate.Value -ne 1 -or $katanaModel.overrides[0].model -ne 'mysticartifacts:item/katana_open') {
    throw 'Muramasa normal/demon model switch is not defined through vanilla item overrides'
}

$obsoleteAssets = @(
    'src/main/java/com/uniye/mysticartifacts/client/render/DeathScytheRenderer.java',
    'src/main/java/com/uniye/mysticartifacts/client/render/MuramasaRenderer.java',
    'src/main/java/com/uniye/mysticartifacts/client/model/FlagSpearModel.java',
    'src/main/java/com/uniye/mysticartifacts/client/render/FlagSpearItemRenderer.java',
    'src/main/java/com/uniye/mysticartifacts/client/render/FlagSpearEntityRenderer.java',
    'src/main/resources/assets/mysticartifacts/geo/death_scythe.geo.json',
    'src/main/resources/assets/mysticartifacts/geo/muramasa.geo.json',
    'src/main/resources/assets/mysticartifacts/geo/fishing_hat.geo.json',
    'src/main/resources/assets/mysticartifacts/animations/death_scythe.animation.json',
    'src/main/resources/assets/mysticartifacts/animations/muramasa.animation.json',
    'src/main/resources/assets/mysticartifacts/animations/fishing_hat.animation.json',
    'src/main/resources/assets/mysticartifacts/textures/item/muramasa.png',
    'src/main/resources/assets/mysticartifacts/models/item/death_scythe_handheld.json',
    'src/main/resources/assets/mysticartifacts/textures/item/death_scythe_icon.png',
    'src/main/resources/assets/mysticartifacts/textures/item/flag_spear_model.png'
)
foreach ($relativePath in $obsoleteAssets) {
    if (Test-Path -LiteralPath (Join-Path $repoRoot $relativePath)) {
        throw "Obsolete GeckoLib asset remains: $relativePath"
    }
}

Write-Output 'No GeckoLib/GeoItem dependency contract: PASS'
