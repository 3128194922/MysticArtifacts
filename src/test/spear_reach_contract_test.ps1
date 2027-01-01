$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$spearPath = Join-Path $projectRoot 'src/main/java/com/uniye/mysticartifacts/item/impl/SpearItem.java'
$spear = Get-Content -Raw $spearPath

if ($spear -notmatch 'SPEAR_REACH_UUID\s*=\s*UUID\.fromString\("2f6d1a7c-9e4b-4c3a-8a51-7b0d4e2c9f10"\)') {
    throw 'Spear reach attribute modifier must use a fixed UUID so it is removed when the spear leaves the main hand'
}
if ($spear -notmatch 'new AttributeModifier\(SPEAR_REACH_UUID,\s*"Spear reach",\s*SPEAR_REACH_BONUS,\s*AttributeModifier\.Operation\.ADDITION\)') {
    throw 'Spear reach modifier must be built from the fixed UUID constant'
}
if ($spear -match 'new AttributeModifier\("Spear reach"') {
    throw 'Spear reach must not use the random-UUID string AttributeModifier constructor'
}
if ($spear -notmatch 'slot == EquipmentSlot\.MAINHAND') {
    throw 'Spear reach bonus must only apply to the main hand slot'
}
if ($spear -notmatch 'ForgeMod\.ENTITY_REACH\.get\(\)') {
    throw 'Spear reach bonus must use Forge entity reach attribute'
}
if ($spear -notmatch 'getAttributeModifiers\(EquipmentSlot slot, ItemStack stack\)[\s\S]{0,700}?builder\.putAll\(modifiers\)') {
    throw 'Spear attribute modifiers must preserve inherited attack damage/speed modifiers'
}
if ($spear -notmatch 'effectiveMaxRange[\s\S]{0,600}?ForgeMod\.ENTITY_REACH\.get\(\)') {
    throw 'Spear effective range must derive the reach bonus from the entity reach attribute'
}

Write-Output 'spear reach contract: PASS'
