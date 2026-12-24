# Run with Minecraft closed. Keep every previous playthrough outside saves.
$ErrorActionPreference = 'Stop'
$name = if ((Split-Path $PSScriptRoot -Leaf) -eq 'RampartLab-template') {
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
