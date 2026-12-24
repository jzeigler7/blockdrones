# Run the complete suite in shared batches and verify every registered fixture ran.
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..\..')
try {
    $expected = [System.Collections.Generic.HashSet[string]]::new()
    $cases = Get-ChildItem -LiteralPath 'src\gameTest\resources\data\blockdrones\test_instance' -Filter '*.json' -File
    foreach ($case in $cases) {
        foreach ($trial in 1..3) {
            [void]$expected.Add("blockdrones:trial_$trial/$($case.BaseName)")
        }
    }
    $total = $expected.Count
    if ($total -eq 0) { throw 'No GameTest fixtures found' }
    & .\gradlew.bat --offline --console=plain -I tools/action-lab/repeat.gradle '-Pfocus=*' -Preps=3 runGameTestServer
    if ($LASTEXITCODE -ne 0) { throw 'Arena stress run failed. See runs\gameTestServer\repeat.xml' }
    [xml]$report = Get-Content -LiteralPath 'runs\gameTestServer\repeat.xml' -Raw
    foreach ($result in $report.SelectNodes('//testcase')) {
        if (!$expected.Remove($result.name) -or $result.SelectSingleNode('failure|error|skipped')) {
            throw "Unexpected, duplicate or unsuccessful trial $($result.name)"
        }
    }
    if ($expected.Count) { throw "Missing trials $($expected -join ', ')" }
    Write-Output "Verified all $total arena trials. Report in runs\gameTestServer\repeat.xml"
} finally {
    try {
        & .\gradlew.bat --offline --console=plain gameTestClasses prepareGameTestServerRun
        if ($LASTEXITCODE -ne 0) { throw 'Restoring normal GameTest configuration failed' }
    } finally {
        Pop-Location
    }
}
