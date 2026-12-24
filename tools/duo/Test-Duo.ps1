# Java 25. Every run uses a new localhost server and two separate development clients.
param([switch]$Play, [switch]$Swap, [switch]$Tactics)
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..\..')
$children = @()
try {
    $java = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\java.exe' } else { (Get-Command java.exe).Source }
    $id = [guid]::NewGuid().ToString('N')
    $root = Join-Path $PWD "runs\duo-$id"
    New-Item -ItemType Directory -Path "$root\host" | Out-Null
    Write-Output "Drone Duo Lab in $root"
    & .\gradlew.bat --offline --no-configuration-cache --console=plain -I tools/duo/duo.gradle prepareDuo
    if ($LASTEXITCODE) { throw 'Duo preparation failed' }
    $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback,0)
    $listener.Start()
    $port = $listener.LocalEndpoint.Port
    $listener.Stop()
    $settings = (Get-Content tools\action-lab\server.properties) -replace '^level-name=.*','level-name=Drone Duo Lab'
    Set-Content -LiteralPath "$root\host\server.properties" -Value ($settings + "server-port=$port" + 'max-players=2') -Encoding ASCII

    # Vanilla offline UUIDs of the two development profiles.
    Set-Content -LiteralPath "$root\host\whitelist.json" -Encoding ASCII -Value '[{"name": "Amber", "uuid": "05ee5e53-2b0d-369a-9d71-45f1d3ada01f"}, {"name": "Blue", "uuid": "3fa9526e-c687-369d-8184-a500dada6b38"}]'

    function Start-DuoProcess($folder, $side, $extra) {
        $argfile = Join-Path $PWD "build\moddev\$($side)Duo.txt"
        $params = @('-Xmx2304m', "-Dduo.id=$id", "-Dduo.play=$Play", "-Dduo.swap=$Swap", "-Dduo.tactics=$Tactics", ('@"' + $argfile + '"')) + $extra
        Start-Process -FilePath $java -ArgumentList $params -WorkingDirectory "$root\$folder" -WindowStyle Hidden -PassThru `
            -RedirectStandardOutput "$root\$folder\stdout.log" -RedirectStandardError "$root\$folder\stderr.log"
    }

    $hostProcess = Start-DuoProcess host server @()
    $children += $hostProcess
    $limit = (Get-Date).AddSeconds(100)
    while (!(Select-String -LiteralPath "$root\host\stdout.log" -SimpleMatch 'Done (' -Quiet)) {
        if ($hostProcess.HasExited -or (Get-Date) -gt $limit) { throw "Server startup failed in $root\host" }
        Start-Sleep -Milliseconds 500
    }
    foreach ($name in 'Amber','Blue') {
        New-Item -ItemType Directory -Path "$root\$name" | Out-Null
        Set-Content -LiteralPath "$root\$name\options.txt" -Encoding ASCII -Value @(
            'onboardAccessibility:false', 'tutorialStep:none', 'pauseOnLostFocus:false', 'guiScale:2',
            'renderDistance:5', 'simulationDistance:5', 'maxFps:60', 'enableVsync:false'
        )
        $children += Start-DuoProcess $name client @('--username',$name,'--quickPlayMultiplayer',"127.0.0.1:$port",'--width','880','--height','540')
    }
    $limit = (Get-Date).AddMinutes(5)
    while (!$hostProcess.HasExited) {
        if (!$Play -and (Get-Date) -gt $limit) { throw "Timed out. Inspect $root" }
        if ($Play -and $children[1].HasExited -and $children[2].HasExited) { break }
        Start-Sleep -Seconds 1
    }
    Select-String -LiteralPath "$root\host\stdout.log" -Pattern 'DUO ' | ForEach-Object { $_.Line }
    $expected = if ($Play) { 'DUO ready 12' } else { 'DUO PASS' }
    if (!(Select-String -LiteralPath "$root\host\stdout.log" -SimpleMatch $expected -Quiet)) {
        throw "Duo check failed. Inspect $root"
    }
} finally {
    try {
        if ($children.Count) { New-Item -ItemType File -Path "$root\stop" -Force | Out-Null }
        foreach ($child in $children) {
            if (!$child.HasExited -and !$child.WaitForExit(15000)) { $child.Kill() }
        }
        & .\gradlew.bat --offline --console=plain gameTestClasses prepareClientRun prepareServerRun
        if ($LASTEXITCODE) { throw 'Failed to restore normal configurations' }
    } finally { Pop-Location }
}
