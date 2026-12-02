<#
  Runs the real backend verification on Windows: compile, all JUnit tests, then Hibernate schema validation against
  the migrated test PostgreSQL. Writes a plain-text report you can paste back, with exact commands and counts.

  Usage (project root, after setup-test-db.ps1):
    powershell -ExecutionPolicy Bypass -File scripts\windows\run-backend-tests.ps1
#>
$ErrorActionPreference = 'Continue'
$root = (Get-Location).Path
if (-not (Test-Path "$root\backend\pom.xml")) { throw 'Run from the project root.' }
if (-not (Test-Path "$root\.local\backend-test-env.ps1")) { throw 'Run scripts\windows\setup-test-db.ps1 first.' }
. "$root\.local\backend-test-env.ps1"

$report = "$root\.local\backend-test-report.txt"
New-Item -ItemType Directory -Force -Path "$root\.local" | Out-Null
"VibeSphere backend verification - $(Get-Date -Format s)" | Set-Content $report
"java: $((java -version 2>&1 | Select-Object -First 1))" | Add-Content $report
"mvn : $((mvn -v 2>&1 | Select-Object -First 1))" | Add-Content $report
"git : $(git rev-parse --short HEAD 2>$null)" | Add-Content $report

function Step($name, $mvnArgs) {
    Write-Host "`n=== $name :  mvn $($mvnArgs -join ' ')" -ForegroundColor Cyan
    "`n=== $name :  mvn $($mvnArgs -join ' ')" | Add-Content $report
    Push-Location "$root\backend"
    try {
        $log = & mvn -B -ntp @mvnArgs 2>&1
        $code = $LASTEXITCODE
    } finally { Pop-Location }
    $log | Out-File -Encoding UTF8 "$root\.local\$($name -replace '\W','_').log"
    $summary = $log | Select-String -Pattern 'Tests run:.*Fail|BUILD (SUCCESS|FAILURE)|ERROR.*(COMPILATION|\.java)|<<< (FAILURE|ERROR)|AssertionFailedError|expected' | Select-Object -Last 60
    $summary | ForEach-Object { $_.Line } | Add-Content $report
    "exit code: $code" | Add-Content $report
    Write-Host ("exit code: $code") -ForegroundColor $(if ($code -eq 0) { 'Green' } else { 'Red' })
    return $code
}

$c1 = Step 'compile'          @('-DskipTests', 'compile')
$c2 = Step 'unit-tests'       @('test')
$c3 = Step 'schema-validation' @('test', '-Dtest=SchemaValidationTest')

"`nRESULT compile=$c1 unit-tests=$c2 schema-validation=$c3" | Add-Content $report
Write-Host "`nRESULT compile=$c1 unit-tests=$c2 schema-validation=$c3" -ForegroundColor Yellow
Write-Host "Report: $report"
Write-Host "Full logs: $root\.local\*.log   Surefire XML: backend\target\surefire-reports"
Write-Host 'Please paste the contents of the report file (and any failing test output) back to continue.'
if ($c1 -ne 0 -or $c2 -ne 0 -or $c3 -ne 0) { exit 1 }
