$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path (Split-Path $PSScriptRoot -Parent) -Parent
$outputDir = Join-Path $projectRoot 'build/flag-spear-profile-test'
$classPathFile = Join-Path $projectRoot 'build/flag-spear-profile-test/classpath.txt'
$sources = @(
    'src/main/java/com/uniye/mysticartifacts/client/flag/FlagSpearTrailProfile.java',
    'src/main/java/com/uniye/mysticartifacts/client/flag/FlagSpearSwingTimeline.java',
    'src/main/java/com/uniye/mysticartifacts/client/flag/FlagSpearClothMath.java',
    'src/main/java/com/uniye/mysticartifacts/entity/FlagSpearPlantMath.java'
)
$testSources = @(
    'src/test/java/com/uniye/mysticartifacts/flag/FlagSpearTrailProfileTest.java',
    'src/test/java/com/uniye/mysticartifacts/flag/FlagSpearMotionTest.java'
)

New-Item -ItemType Directory -Path $outputDir -Force | Out-Null
$compileArgs = @('-encoding', 'UTF-8', '-d', $outputDir) +
    ($sources | ForEach-Object { Join-Path $projectRoot $_ }) +
    ($testSources | ForEach-Object { Join-Path $projectRoot $_ })
& 'C:/Program Files/Java/jdk-17/bin/javac.exe' @compileArgs
if ($LASTEXITCODE -ne 0) { throw 'Flag spear pure math test compilation failed' }

& 'C:/Program Files/Java/jdk-17/bin/java.exe' -cp $outputDir com.uniye.mysticartifacts.flag.FlagSpearTrailProfileTest
if ($LASTEXITCODE -ne 0) { throw 'Flag spear trail profile test failed' }

& 'C:/Program Files/Java/jdk-17/bin/java.exe' -cp $outputDir com.uniye.mysticartifacts.flag.FlagSpearMotionTest
if ($LASTEXITCODE -ne 0) { throw 'Flag spear motion test failed' }

Write-Output 'flag spear trail profile + motion contract: PASS'
