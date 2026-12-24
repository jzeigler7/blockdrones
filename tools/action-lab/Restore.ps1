# Run with Minecraft closed. Keep every previous playthrough outside saves.
$ErrorActionPreference = 'Stop'
$folder = Split-Path $PSScriptRoot -Leaf
$name = if ($folder -eq 'RingLab-template') {
    'Drone Ring Lab'
} elseif ($folder -eq 'SentryLab-template') {
    'Drone Sentry Lab'
} elseif ($folder -eq 'ReliabilityLab-template') {
    'Drone Reliability Lab'
} elseif ($folder -eq 'CleanupLab-template') {
    'Drone Cleanup Lab'
} elseif ($folder -eq 'WideLab-template') {
    'Drone Wide Lab'
} elseif ($folder -eq 'HarvestLab-template') {
    'Drone Harvest Lab'
} elseif ($folder -eq 'ReinforcementLab-template') {
    'Drone Reinforcement Lab'
} elseif ($folder -eq 'CrewLab-template') {
    'Drone Crew Lab'
} elseif ($folder -eq 'ReclaimLab-template') {
    'Drone Reclaim Lab'
} elseif ($folder -eq 'StrideLab-template') {
    'Drone Stride Lab'
} elseif ($folder -eq 'GroveLab-template') {
    'Drone Grove Lab'
} elseif ($folder -eq 'VolleyLab-template') {
    'Drone Volley Lab'
} elseif ($folder -eq 'RampartLab-template') {
    'Drone Rampart Lab'
} else {
    'Drone Squad Action Lab'
}
$template = Join-Path $PSScriptRoot $name
$saves = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '..\client\saves'))
$destination = Join-Path $saves $name
if (!(Test-Path -LiteralPath (Join-Path $template 'level.dat'))) { throw 'Missing action template' }
if (!(Test-Path -LiteralPath $saves)) { New-Item -ItemType Directory -Path $saves | Out-Null }
if (Test-Path -LiteralPath $destination) {
    $old = Get-Item -LiteralPath $destination
    if ($old.FullName -ne $destination -or ($old.Attributes -band [IO.FileAttributes]::ReparsePoint)) {
        throw 'Unexpected destination'
    }
    $backup = Join-Path $PSScriptRoot ('Played-' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff'))
    Move-Item -LiteralPath $destination -Destination $backup
    Write-Output "Archived previous playthrough in $backup"
}
Copy-Item -LiteralPath $template -Destination $destination -Recurse
Write-Output "Restored $destination"
