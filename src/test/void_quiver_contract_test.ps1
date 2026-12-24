$ErrorActionPreference = 'Stop'

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '../..')).Path
$sourceRoot = Join-Path $projectRoot 'src\main'
$javaRoot = Join-Path $sourceRoot 'java\com\uniye\mysticartifacts'

function Assert-Condition([bool]$condition, [string]$message) {
    if (-not $condition) {
        throw "Contract check failed: $message"
    }
}

$itemPath = Join-Path $javaRoot 'item\impl\VoidQuiverItem.java'
$eventPath = Join-Path $javaRoot 'event\VoidQuiverEvents.java'
$logicPath = Join-Path $javaRoot 'util\VoidQuiverLogic.java'
$rendererPath = Join-Path $javaRoot 'client\render\VoidQuiverRenderer.java'
$modItemsPath = Join-Path $javaRoot 'init\ModItems.java'
$creativeTabPath = Join-Path $javaRoot 'init\ModCreativeModTabs.java'
$charmTagPath = Join-Path $sourceRoot 'resources\data\curios\tags\items\charm.json'
$backTagPath = Join-Path $sourceRoot 'resources\data\curios\tags\items\back.json'
$zhLangPath = Join-Path $sourceRoot 'resources\assets\mysticartifacts\lang\zh_cn.json'
$enLangPath = Join-Path $sourceRoot 'resources\assets\mysticartifacts\lang\en_us.json'
$texturePath = Join-Path $sourceRoot 'resources\assets\mysticartifacts\textures\item\void_quiver.png'
$modelPath = Join-Path $sourceRoot 'resources\assets\mysticartifacts\models\item\void_quiver.json'

foreach ($path in @($itemPath, $eventPath, $logicPath, $rendererPath, $modItemsPath, $creativeTabPath, $charmTagPath, $zhLangPath, $enLangPath)) {
    Assert-Condition (Test-Path -LiteralPath $path) "required file is missing: $path"
}

$modItems = Get-Content -LiteralPath $modItemsPath -Raw
$creativeTab = Get-Content -LiteralPath $creativeTabPath -Raw
$itemText = Get-Content -LiteralPath $itemPath -Raw
$eventText = Get-Content -LiteralPath $eventPath -Raw
$logicText = Get-Content -LiteralPath $logicPath -Raw
$rendererText = Get-Content -LiteralPath $rendererPath -Raw
$charmTag = Get-Content -LiteralPath $charmTagPath -Raw

Assert-Condition ($modItems -match 'VOID_QUIVER\s*=\s*ITEMS\.register\("void_quiver"') 'void_quiver must be registered in ModItems'
Assert-Condition ($modItems -match 'new VoidQuiverItem') 'void_quiver must use VoidQuiverItem'
Assert-Condition ($creativeTab -match 'ModItems\.VOID_QUIVER\.get\(\)') 'void_quiver must be in the creative tab'
Assert-Condition ($itemText -match 'implements ICurioItem') 'VoidQuiverItem must implement ICurioItem'
Assert-Condition ($itemText -match 'canEquipFromUse') 'VoidQuiverItem must support right-click equip'
Assert-Condition ($itemText -match 'ModItems\.VOID_QUIVER\.get\(\)') 'VoidQuiverItem must detect its own equipped stack'

Assert-Condition ($charmTag -match '"mysticartifacts:void_quiver"') 'void_quiver must be tagged for Curios charm slot'
if (Test-Path -LiteralPath $backTagPath) {
    $backTag = Get-Content -LiteralPath $backTagPath -Raw
    Assert-Condition (-not ($backTag -match 'mysticartifacts:void_quiver')) 'void_quiver must not be placed on the back-slot tag in this task'
}

Assert-Condition ($logicText -match 'FIELD_COUNT\s*=\s*4') 'logic must define four fields'
Assert-Condition ($logicText -match 'FIELD_WIDTH\s*=\s*1\.025D') 'logic must define the shrunk rectangular field width'
Assert-Condition ($logicText -match 'FIELD_HEIGHT\s*=\s*0\.75D') 'logic must define the shrunk rectangular field height'
Assert-Condition ($logicText -match 'FIELD_BOTTOM_OFFSET\s*=\s*1\.125D') 'logic must preserve the field center height'
Assert-Condition ($logicText -match 'record FieldRect') 'logic must model fields as rectangles'
Assert-Condition ($logicText -match 'fieldRects\(') 'logic must expose the shared rectangle list'
Assert-Condition ($logicText -match 'ARROW_SPEED_BONUS\s*=\s*0\.75D') 'logic must define a 75 percent speed bonus'
Assert-Condition ($logicText -match 'segmentIntersectsField') 'logic must test swept segments against fields'
Assert-Condition (-not ($logicText -match 'FIELD_RADIUS|FieldPoint')) 'logic must not retain the old spherical field geometry'

Assert-Condition ($eventText -match 'PlayerTickEvent') 'event handler must tick equipped players'
Assert-Condition ($eventText -match 'ServerPlayer player') 'event handler must be server-authoritative'
Assert-Condition ($eventText -match 'arrow\.getOwner\(\)\s*==\s*player') 'only arrows owned by the wearer may be boosted'
Assert-Condition ($eventText -match 'ARROW_SPEED_MULTIPLIER') 'boost must use the shared speed multiplier'
Assert-Condition ($eventText -match 'BOOSTED_TAG') 'boosted arrows must be marked'
Assert-Condition ($eventText -match 'putBoolean\(BOOSTED_TAG,\s*true\)') 'boosted arrows must be marked once'
Assert-Condition ($eventText -match 'VoidQuiverLogic\.fieldRects\(') 'event handler must reuse shared rectangular geometry'
Assert-Condition (-not ($eventText -match 'ParticleTypes|spawnFieldVisuals')) 'force field visuals must be client-side rectangles, not particles'

Assert-Condition ($rendererText -match 'RenderLevelStageEvent') 'void quiver renderer must hook level rendering'
Assert-Condition ($rendererText -match 'AFTER_TRANSLUCENT_BLOCKS') 'void quiver renderer must use the Dyeing level stage'
Assert-Condition ($rendererText -match 'DefaultVertexFormat\.POSITION_COLOR') 'void quiver renderer must use a pure-color vertex format'
Assert-Condition ($rendererText -match 'VertexFormat\.Mode\.QUADS') 'void quiver renderer must render rectangular quads'
Assert-Condition ($rendererText -match 'GameRenderer::getPositionColorShader') 'void quiver renderer must use the pure-color shader'
Assert-Condition ($rendererText -match 'RenderSystem\.setShaderColor\(1\.0F,\s*1\.0F,\s*1\.0F,\s*1\.0F\)') 'void quiver renderer must reset color modulation before drawing'
Assert-Condition ($rendererText -match 'VoidQuiverItem\.isWearing') 'void quiver renderer must only draw for wearers'
Assert-Condition ($rendererText -match 'VoidQuiverLogic\.fieldRects\(') 'void quiver renderer must draw the authoritative hit rectangles'
Assert-Condition ($rendererText -match '0x87\s*/\s*255\.0F') 'void quiver rectangle must use the item texture purple red channel'
Assert-Condition ($rendererText -match '0x50\s*/\s*255\.0F') 'void quiver rectangle must use the item texture purple green channel'
Assert-Condition ($rendererText -match '0xCF\s*/\s*255\.0F') 'void quiver rectangle must use the item texture purple blue channel'

$zhLang = Get-Content -LiteralPath $zhLangPath -Raw | ConvertFrom-Json
$enLang = Get-Content -LiteralPath $enLangPath -Raw | ConvertFrom-Json
Assert-Condition ($zhLang.'item.mysticartifacts.void_quiver' -eq '虚无箭袋') 'Chinese item name must be 虚无箭袋'
Assert-Condition ($zhLang.'tooltip.mysticartifacts.void_quiver.speed' -match '%s%%') 'Chinese speed tooltip must format the percentage'
Assert-Condition ($enLang.'item.mysticartifacts.void_quiver' -eq 'Void Quiver') 'English item name must be Void Quiver'
Assert-Condition ($enLang.'tooltip.mysticartifacts.void_quiver.speed' -match '%s%%') 'English speed tooltip must format the percentage'

Assert-Condition (Test-Path -LiteralPath $texturePath) 'void_quiver texture is missing'
Assert-Condition (Test-Path -LiteralPath $modelPath) 'void_quiver item model is missing'

$modelJson = Get-Content -LiteralPath $modelPath -Raw | ConvertFrom-Json
Assert-Condition ($modelJson.parent -eq 'minecraft:item/generated') 'void_quiver model must use minecraft:item/generated'
Assert-Condition ($modelJson.textures.layer0 -eq 'mysticartifacts:item/void_quiver') 'void_quiver model must reference its item texture'

Add-Type -AssemblyName System.Drawing
$texture = [System.Drawing.Image]::FromFile($texturePath)
try {
    Assert-Condition ($texture.Width -eq 16 -and $texture.Height -eq 16) 'void_quiver texture must be 16x16'
    Assert-Condition ($texture.PixelFormat -eq [System.Drawing.Imaging.PixelFormat]::Format32bppArgb) 'void_quiver texture must have an alpha channel'
}
finally {
    $texture.Dispose()
}

$javac = 'C:\Program Files\Java\jdk-17\bin\javac.exe'
$java = 'C:\Program Files\Java\jdk-17\bin\java.exe'
$testSourcePath = Join-Path $projectRoot 'src\test\java\com\uniye\mysticartifacts\util\VoidQuiverLogicTest.java'
Assert-Condition (Test-Path -LiteralPath $javac) 'JDK 17 javac is required for the pure logic test'
Assert-Condition (Test-Path -LiteralPath $java) 'JDK 17 java is required for the pure logic test'
Assert-Condition (Test-Path -LiteralPath $testSourcePath) 'VoidQuiverLogicTest is missing'

$testOutputDir = Join-Path $projectRoot 'build\tmp\void_quiver_logic_test'
$resolvedProjectRoot = [IO.Path]::GetFullPath($projectRoot).TrimEnd('\') + '\'
$resolvedTestOutputDir = [IO.Path]::GetFullPath($testOutputDir)
Assert-Condition ($resolvedTestOutputDir.StartsWith($resolvedProjectRoot, [StringComparison]::OrdinalIgnoreCase)) 'test output must stay inside the repository'
if (Test-Path -LiteralPath $resolvedTestOutputDir) {
    Remove-Item -LiteralPath $resolvedTestOutputDir -Recurse -Force
}
New-Item -ItemType Directory -Path $resolvedTestOutputDir -Force | Out-Null

& $javac -encoding UTF-8 -d $resolvedTestOutputDir $logicPath $testSourcePath
if ($LASTEXITCODE -ne 0) {
    throw 'VoidQuiverLogic and VoidQuiverLogicTest failed to compile'
}
& $java -cp $resolvedTestOutputDir com.uniye.mysticartifacts.util.VoidQuiverLogicTest
if ($LASTEXITCODE -ne 0) {
    throw 'VoidQuiverLogicTest failed'
}

Write-Output 'Void Quiver contract and logic checks passed.'
