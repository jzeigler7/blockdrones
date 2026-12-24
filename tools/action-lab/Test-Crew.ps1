# Requires the matching lab template and a graphical Java 25 dev setup.
param([switch]$Reinforce, [switch]$Four, [switch]$Wide, [switch]$Cleanup, [switch]$Reliability, [switch]$Sentry, [switch]$Ring)
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..\..')
try {
    $lab = if ($Ring) { 'Ring' } elseif ($Sentry) { 'Sentry' } elseif ($Reliability) { 'Reliability' } elseif ($Cleanup) { 'Cleanup' } elseif ($Wide) { 'Wide' } elseif ($Four) { 'Harvest' } elseif ($Reinforce) { 'Reinforcement' } else { 'Crew' }
    $template = "runs\${lab}Lab-template\Drone $lab Lab"
    if (!(Test-Path -LiteralPath "$template\level.dat")) { throw "Missing $lab template" }
    $id = [guid]::NewGuid().ToString('N')
    $dir = "runs\009\crew-$id"
    New-Item -ItemType Directory -Path "$dir\saves" | Out-Null
    Copy-Item -LiteralPath $template -Destination "$dir\saves" -Recurse
    Set-Content -LiteralPath "$dir\options.txt" -Encoding ASCII -Value @(
        'onboardAccessibility:false', 'tutorialStep:none', 'pauseOnLostFocus:false', 'guiScale:2'
    )
    Write-Output "Disposable replay in $dir"
    try {
        & .\gradlew.bat --offline --console=plain -I tools/action-lab/replay.gradle "-PcrewReplay=$id" "-PcrewLab=$lab" runClient
        if ($LASTEXITCODE -ne 0) { throw 'Client run failed' }
        if (!(Select-String -LiteralPath "$dir\logs\latest.log" -SimpleMatch 'CREW_CHECK PASS' -Quiet)) {
            throw "Replay incomplete or failed. See $dir\logs\latest.log"
        }
    } finally {
        & .\gradlew.bat --offline --console=plain gameTestClasses prepareClientRun
        if ($LASTEXITCODE -ne 0) { throw 'Normal client run preparation failed' }
    }
} finally {
    Pop-Location
}
