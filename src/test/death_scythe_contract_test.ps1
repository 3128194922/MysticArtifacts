$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$javaRoot = Join-Path $projectRoot 'main/java/com/uniye/mysticartifacts'
$assetRoot = Join-Path $projectRoot 'main/resources/assets/mysticartifacts'

function Read-Required([string] $relativePath) {
    $path = Join-Path $projectRoot $relativePath
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) {
        throw "Missing Death Scythe file: $relativePath"
    }
    return Get-Content -LiteralPath $path -Raw
}

function Require-Match([string] $source, [string] $pattern, [string] $label) {
    if ($source -notmatch $pattern) {
        throw "Death Scythe contract failed: $label"
    }
}

function Require-NoMatch([string] $source, [string] $pattern, [string] $label) {
    if ($source -match $pattern) {
        throw "Death Scythe contract failed: $label"
    }
}

function Remove-JavaComments([string] $source) {
    $pattern = '(?s)(?<literal>"(?:\\.|[^"\\])*"|''(?:\\.|[^''\\])*'')|(?<comment>/\*.*?\*/|//[^\r\n]*)'
    return [regex]::Replace($source, $pattern,
        [System.Text.RegularExpressions.MatchEvaluator] {
            param($match)
            if ($match.Groups['comment'].Success) { return ' ' }
            return $match.Value
        })
}

$items = Read-Required 'main/java/com/uniye/mysticartifacts/init/ModItems.java'
$tabs = Read-Required 'main/java/com/uniye/mysticartifacts/init/ModCreativeModTabs.java'
$config = Read-Required 'main/java/com/uniye/mysticartifacts/Config.java'
$modConfigs = Read-Required 'main/java/com/uniye/mysticartifacts/config/ModConfigs.java'
$modEntrypoint = Read-Required 'main/java/com/uniye/mysticartifacts/MysticArtifacts.java'
$item = Read-Required 'main/java/com/uniye/mysticartifacts/item/impl/DeathScytheItem.java'
$clientState = Read-Required 'main/java/com/uniye/mysticartifacts/client/deathscythe/DeathScytheClientState.java'
$slashRenderer = Read-Required 'main/java/com/uniye/mysticartifacts/client/deathscythe/DeathScytheSlashRenderer.java'
$outlineRenderer = Read-Required 'main/java/com/uniye/mysticartifacts/client/deathscythe/DeathScytheOutlineRenderer.java'
$logic = Read-Required 'main/java/com/uniye/mysticartifacts/util/DeathScytheLogic.java'
$network = Read-Required 'main/java/com/uniye/mysticartifacts/network/NetworkHandler.java'
$packet = Read-Required 'main/java/com/uniye/mysticartifacts/network/DeathScytheSlashPacket.java'
$sounds = Read-Required 'main/java/com/uniye/mysticartifacts/init/ModSounds.java'
$soundsJson = Read-Required 'main/resources/assets/mysticartifacts/sounds.json'
$modelJson = Read-Required 'main/resources/assets/mysticartifacts/models/item/death_scythe.json'

Require-Match $items 'DEATH_SCYTHE\s*=\s*ITEMS\.register\("death_scythe"' 'item registry ID'
Require-Match $items 'new DeathScytheItem\(new Item\.Properties\(\)\.stacksTo\(1\)\)' 'item registry factory'
Require-Match $tabs 'pOutput\.accept\(ModItems\.DEATH_SCYTHE\.get\(\)\)' 'creative tab entry'
Require-Match $config 'defineInRange\("DeathScytheEnergyTicks",\s*100,' 'energy config default'
Require-Match $config 'defineInRange\("DeathScytheRightClickCooldown",\s*20,' 'cooldown config default'
Require-Match $config 'defineInRange\("DeathScytheAttackDamage",\s*8\.0,' 'attack damage config default'
Require-Match $config 'defineInRange\("DeathScytheSlashEffectTicks",\s*10,' 'slash effect duration config default'
Require-Match $config 'DeathScytheEnergyTicks\s*=\s*DEATH_SCYTHE_ENERGY_TICKS\.get\(\)' 'energy config load'
Require-Match $config 'DeathScytheRightClickCooldown\s*=\s*DEATH_SCYTHE_RIGHT_CLICK_COOLDOWN\.get\(\)' 'cooldown config load'
Require-Match $config 'DeathScytheAttackDamage\s*=\s*DEATH_SCYTHE_ATTACK_DAMAGE\.get\(\)' 'attack damage config load'
Require-Match $config 'DeathScytheSlashEffectTicks\s*=\s*DEATH_SCYTHE_SLASH_EFFECT_TICKS\.get\(\)' 'slash effect duration config load'
Require-Match $modConfigs 'registerConfig\(ModConfig\.Type\.COMMON,\s*Config\.SPEC\)' 'Config.SPEC common registration'
Require-Match $modEntrypoint 'ModConfigs\.register\(\)' 'main entrypoint config registration'
Require-Match $logic 'ENERGY_TICKS\s*=\s*100\s*;' '100 tick energy logic'
Require-Match $logic 'RIGHT_CLICK_COOLDOWN_TICKS\s*=\s*20\s*;' '20 tick cooldown logic'
Write-Output 'PASS registry/config (death_scythe, 8.0, 100, 20, 10)'

foreach ($entry in @(
    @('TAG_TARGET_UUID', 'TargetUUID'),
    @('TAG_ENERGY_UNTIL', 'EnergyUntil'),
    @('TAG_SLASH_SEQUENCE', 'SlashSequence')
)) {
    Require-Match $item ("{0}\s*=\s*`"{1}`"" -f $entry[0], $entry[1]) "NBT key $($entry[1])"
}
Require-Match $item 'putUUID\(TAG_TARGET_UUID,\s*targetUUID\)' 'target UUID persistence'
Require-Match $item 'putLong\(TAG_ENERGY_UNTIL,\s*energyUntil\)' 'energy expiry persistence'
Require-Match $item 'tag\.remove\(TAG_TARGET_UUID\)' 'target cleanup'
Require-Match $item 'tag\.remove\(TAG_ENERGY_UNTIL\)' 'energy cleanup'
Require-Match $item 'tag\.remove\(TAG_SLASH_SEQUENCE\)' 'sequence cleanup'
Require-Match $item 'TAG_ENERGY_DURATION_TICKS\s*=\s*"EnergyDurationTicks"' 'server-recorded duration key'
Require-Match $item 'int energyDurationTicks\s*=\s*Config\.DeathScytheEnergyTicks' 'server captures duration once per hit'
Require-Match $item 'putInt\(TAG_ENERGY_DURATION_TICKS,\s*energyDurationTicks\)' 'server records captured energy duration at hit'
Require-Match $item 'tag\.remove\(TAG_ENERGY_DURATION_TICKS\)' 'duration cleanup'
Require-Match $item 'getEnergyDurationTicks\(stack\)' 'client bar uses recorded duration'
Require-NoMatch $clientState '\bConfig\.' 'client slash duration does not read COMMON config'
Require-Match $clientState 'new Slash\(origin,\s*target,\s*sequence,\s*durationTicks,\s*seed,\s*startTick\)' 'client preserves packet duration'
Require-Match $item 'Config\.DeathScytheAttackDamage\s*-\s*1\.0D' 'configured total attack damage subtracts base one'
Require-Match $item 'new AttributeModifier\(BASE_ATTACK_DAMAGE_UUID,' 'standard mainhand attack modifier UUID'
Require-NoMatch $item 'new AttributeModifier\(UUID\.fromString\(' 'no separate attack UUID'
Require-Match $item 'getDefaultAttributeModifiers\(EquipmentSlot slot\)' 'Forge 1.20.1 default attribute method'
Require-Match $item 'addCooldown\(this,\s*Config\.DeathScytheRightClickCooldown\)' 'configured right-click cooldown'
Require-Match $item 'ModSounds\.DEATH_SCYTHE_ZAP\.get\(\)' 'right-click sound trigger'
Require-Match $item 'playSound\(null,\s*player\.getX\(\),\s*player\.getY\(\),\s*player\.getZ\(\),\s*ModSounds\.DEATH_SCYTHE_ZAP\.get\(\)' 'sound only after attack path'
Write-Output 'PASS NBT keys and cleanup'

Require-NoMatch $item '\bGeoItem\b|\bGeckoLib\b|triggerAnim|registerControllers' 'death scythe has no GeoItem animation dependency'
Require-Match $network '(?s)DeathScytheSlashPacket::handle,\s*java\.util\.Optional\.of\(net\.minecraftforge\.network\.NetworkDirection\.PLAY_TO_CLIENT\)' 'slash packet direction'
Require-Match $packet 'DistExecutor\.unsafeRunWhenOn\(Dist\.CLIENT' 'packet client dispatch gate'
Require-Match $slashRenderer 'slash\.origin\(\)\.lerp\(slash\.target\(\),\s*0\.0D\)' 'right-click line starts at player'
Require-Match $slashRenderer 'slash\.origin\(\)\.lerp\(slash\.target\(\),\s*1\.0D\)' 'right-click line reaches target'
Require-NoMatch $slashRenderer 'double head\s*=|double tail\s*=' 'no moving slash head/tail'
Require-Match $outlineRenderer 'RenderLevelStageEvent\.Stage\.AFTER_ENTITIES' 'target outline render stage'
Require-Match $outlineRenderer 'DeathScytheTargetClientState\.targetUUID' 'target outline reads synchronized UUID'
Require-Match $outlineRenderer 'outlineBufferSource\(\)' 'target outline uses vanilla outline buffer'
Require-Match $outlineRenderer 'getMainHandItem\(\)|getOffhandItem\(\)' 'target outline checks held scythe'
Require-Match $outlineRenderer 'dispatcher\.render\(target,\s*targetPosition\.x,\s*targetPosition\.y,\s*targetPosition\.z' 'target outline uses interpolated camera-relative entity render'
Require-Match $sounds 'DEATH_SCYTHE_ZAP\s*=\s*SOUNDS\.register\("entity\.death_scythe_zap"' 'death scythe sound registry'
Require-Match $soundsJson '"entity\.death_scythe_zap"' 'death scythe sound json event'
Require-Match $item 'if \(level\.isClientSide\)' 'logical client gate'
Require-Match $item 'level instanceof ServerLevel serverLevel' 'server level gate'
Require-Match $item 'target\.hurt\(level\.damageSources\(\)\.playerAttack\(player\),\s*damage\)' 'server attack damage'
Require-Match $item 'public boolean isDamageable\(ItemStack stack\)\s*\{\s*return false;' 'real durability disabled'
Require-NoMatch (Remove-JavaComments $item) '\b(hurtAndBreak|setDamageValue|damageItem)\s*\(' 'no durability consumption'
Write-Output 'PASS texture item/packet/client gate/no durability'

foreach ($relativePath in @(
    'main/java/com/uniye/mysticartifacts/item/impl/DeathScytheItem.java',
    'main/java/com/uniye/mysticartifacts/network/DeathScytheSlashPacket.java',
    'main/java/com/uniye/mysticartifacts/util/DeathScytheLogic.java'
)) {
    $code = Remove-JavaComments (Read-Required $relativePath)
    Require-NoMatch $code '\bnet\.minecraft\.client\b' "$relativePath imports/references client classes"
    Require-NoMatch $code '\bexample\b' "$relativePath contains example"
}
Write-Output 'PASS common Java comment-stripped client/example scan (3 files)'

$model = Read-Required 'main/resources/assets/mysticartifacts/models/item/death_scythe.json' | ConvertFrom-Json
if ($model.loader -ne 'forge:separate_transforms' -or $model.base.parent -ne 'mysticartifacts:item/weapon_handheld' -or $model.base.textures.layer0 -ne 'mysticartifacts:item/death_scythe_held' -or $model.perspectives.gui.parent -ne 'minecraft:item/generated' -or $model.perspectives.gui.textures.layer0 -ne 'mysticartifacts:item/death_scythe') {
    throw 'Death Scythe contract failed: 64x handheld and 16x GUI textures are not split'
}
$texturePath = Join-Path $assetRoot 'textures/item/death_scythe.png'
if (-not (Test-Path -LiteralPath $texturePath -PathType Leaf)) { throw 'Death Scythe contract failed: missing PNG' }
$png = [System.IO.File]::ReadAllBytes($texturePath)
if ($png.Length -lt 24 -or [System.BitConverter]::ToString($png[0..7]) -ne '89-50-4E-47-0D-0A-1A-0A') {
    throw 'Death Scythe contract failed: PNG signature'
}
$width = [System.Net.IPAddress]::NetworkToHostOrder([System.BitConverter]::ToInt32($png, 16))
$height = [System.Net.IPAddress]::NetworkToHostOrder([System.BitConverter]::ToInt32($png, 20))
if ($width -ne 16 -or $height -ne 16) { throw "Death Scythe contract failed: replacement PNG ${width}x${height}" }
$heldTexturePath = Join-Path $assetRoot 'textures/item/death_scythe_held.png'
if (-not (Test-Path -LiteralPath $heldTexturePath -PathType Leaf)) { throw 'Death Scythe contract failed: missing 64x64 handheld PNG' }
$heldPng = [System.IO.File]::ReadAllBytes($heldTexturePath)
$heldWidth = [System.Net.IPAddress]::NetworkToHostOrder([System.BitConverter]::ToInt32($heldPng, 16))
$heldHeight = [System.Net.IPAddress]::NetworkToHostOrder([System.BitConverter]::ToInt32($heldPng, 20))
if ($heldWidth -ne 64 -or $heldHeight -ne 64) { throw "Death Scythe contract failed: held PNG ${heldWidth}x${heldHeight}" }
Write-Output 'PASS 64x64 held texture and 16x16 GUI texture'
$soundPath = Join-Path $assetRoot 'sounds/death_scythe_zap.ogg'
if (-not (Test-Path -LiteralPath $soundPath -PathType Leaf)) { throw 'Death Scythe contract failed: missing right-click OGG' }
$soundBytes = [System.IO.File]::ReadAllBytes($soundPath)
if ($soundBytes.Length -lt 4 -or [System.Text.Encoding]::ASCII.GetString($soundBytes, 0, 4) -ne 'OggS') {
    throw 'Death Scythe contract failed: invalid right-click OGG'
}
Write-Output "PASS right-click sound (OGG $($soundBytes.Length) bytes)"
