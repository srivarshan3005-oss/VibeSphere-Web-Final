<#
  Checks everything needed to run the VibeSphere backend tests on Windows 11.
  Usage (from the project root):  powershell -ExecutionPolicy Bypass -File scripts\windows\check-environment.ps1
  Changes nothing. Exit code 0 = ready, 1 = something is missing.
#>
$ErrorActionPreference = 'Continue'
$problems = 0

function Test-Tool($name, $cmd, $versionArgs, $hint) {
    $found = Get-Command $cmd -ErrorAction SilentlyContinue
    if (-not $found) {
        Write-Host "[MISSING] $name - $hint" -ForegroundColor Red
        $script:problems++
        return $null
    }
    $out = (& $cmd @versionArgs 2>&1 | Select-Object -First 2) -join ' '
    Write-Host "[ OK ] $name : $out" -ForegroundColor Green
    return $out
}

$java = Test-Tool 'Java'  'java' @('-version') 'Install JDK 21 (e.g. Temurin 21) and make sure JAVA_HOME and PATH point to it.'
if ($java -and $java -notmatch '"21\.') { Write-Host "[WARN] Java is not 21. The project targets Java 21." -ForegroundColor Yellow; $problems++ }

Test-Tool 'Maven' 'mvn' @('-v') 'Install Apache Maven 3.9+ and add its bin folder to PATH.' | Out-Null
Test-Tool 'psql'  'psql' @('--version') 'Install PostgreSQL 16 and add C:\Program Files\PostgreSQL\16\bin to PATH.' | Out-Null
Test-Tool 'Node'  'node' @('-v') 'Install Node.js 22 LTS (needed only for the web tests).' | Out-Null
Test-Tool 'Git'   'git'  @('--version') 'Install Git for Windows.' | Out-Null

if (-not (Test-Path 'backend\pom.xml')) {
    Write-Host '[MISSING] backend\pom.xml - run this script from the project root.' -ForegroundColor Red
    $problems++
}

# PostgreSQL service reachable?
if (Get-Command pg_isready -ErrorAction SilentlyContinue) {
    $r = & pg_isready -h localhost -p 5432 2>&1
    if ($LASTEXITCODE -eq 0) { Write-Host "[ OK ] PostgreSQL is accepting connections: $r" -ForegroundColor Green }
    else { Write-Host "[MISSING] PostgreSQL is not accepting connections on localhost:5432 ($r). Start the 'postgresql-x64-16' service." -ForegroundColor Red; $problems++ }
}

if ($problems -gt 0) { Write-Host "`n$problems problem(s) found. Fix them and run this script again." -ForegroundColor Red; exit 1 }
Write-Host "`nEnvironment looks ready." -ForegroundColor Green
exit 0
