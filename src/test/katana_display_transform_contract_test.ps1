$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$modelPath = Join-Path $projectRoot 'main/resources/assets/mysticartifacts/models/item/weapon_handheld.json'
$model = Get-Content -Raw $modelPath | ConvertFrom-Json

if ($model.parent -ne 'minecraft:item/handheld') {
    throw 'The shared weapon model must inherit vanilla handheld rendering'
}

$expected = @{
    thirdperson_righthand = @{ rotation = @(0, -90, 55); translation = @(0, 4, 0.5) }
    thirdperson_lefthand  = @{ rotation = @(0, 90, -55); translation = @(0, 4, 0.5) }
    firstperson_righthand = @{ rotation = @(0, -90, 25); translation = @(-2.25, 3.2, 1.13) }
    firstperson_lefthand  = @{ rotation = @(0, 90, -25); translation = @(-2.25, 3.2, 1.13) }
}

foreach ($displayName in $expected.Keys) {
    $actual = $model.display.$displayName
    if ($null -eq $actual) {
        throw "Shared weapon model is missing display transform: $displayName"
    }
    if (($actual.scale -join ',') -ne '1,1,1') {
        throw "Expected unit scale for $displayName"
    }

    foreach ($propertyName in $expected[$displayName].Keys) {
        $actualValues = @($actual.$propertyName)
        $expectedValues = @($expected[$displayName][$propertyName])
        if (($actualValues -join ',') -ne ($expectedValues -join ',')) {
            throw "Unexpected $displayName.$propertyName transform"
        }
    }
}

Write-Output 'weapon display transform contract: PASS'
