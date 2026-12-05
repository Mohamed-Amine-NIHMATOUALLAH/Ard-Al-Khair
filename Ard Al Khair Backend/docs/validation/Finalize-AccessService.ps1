#Requires -Version 5.1
[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$report = Join-Path $root 'docs\validation\ACCESS_SERVICE_FINAL_RUN.md'
$results = New-Object System.Collections.Generic.List[string]
$exitCode = 0
. (Join-Path $PSScriptRoot 'NativeValidation.ps1')

function Add-Result([string]$value) { [void]$results.Add($value) }
function Pass([string]$name) { Add-Result "PASS $name"; Write-Host "PASS $name" -ForegroundColor Green }
function Block([string]$name, [string]$detail) { Add-Result "BLOCKED $name - $detail"; Write-Host "BLOCKED $name - $detail" -ForegroundColor Yellow }
function Fail([string]$name, [string]$detail) { $script:exitCode = 1; Add-Result "FAIL $name - $detail"; Write-Host "FAIL $name - $detail" -ForegroundColor Red }
function Run-Native([string]$file, [string[]]$arguments) { $r = Invoke-ValidationNative -FileName $file -NativeArguments $arguments; Assert-ValidationNativeSuccess -Label $file -Result $r; return $r }

try {
    Set-Location -LiteralPath $root
    if (Test-Path -LiteralPath "$env:USERPROFILE\.jdks\ms-21.0.11\bin\java.exe") { $env:JAVA_HOME = "$env:USERPROFILE\.jdks\ms-21.0.11"; $env:Path = "$env:JAVA_HOME\bin;$env:Path" }
    $java = Run-Native 'cmd.exe' @('/c', 'java -version 2>&1')
    if (($java.Stdout + $java.Stderr) -notmatch '21\.') { throw 'Java 21 requis.' }; Pass 'Java 21'
    [void](Run-Native 'cmd.exe' @('/c', '.\mvnw.cmd', '-version')); Pass 'Maven'

    $savedDockerHost = $env:DOCKER_HOST; $dockerHosts = @(); if ($savedDockerHost) { $dockerHosts += $savedDockerHost }; $dockerHosts += @('npipe:////./pipe/docker_engine', 'npipe:////./pipe/dockerDesktopLinuxEngine'); $dockerReady = $false
    foreach ($candidate in ($dockerHosts | Select-Object -Unique)) {
        $env:DOCKER_HOST = $candidate
        $probe = Invoke-ValidationNative -FileName 'docker' -NativeArguments @('version', '--format', '{{.Server.Version}}')
        if ($probe.ExitCode -eq 0) { $dockerReady = $true; Pass "Docker $candidate"; break }
    }
    if (-not $dockerReady) { if ($savedDockerHost) { $env:DOCKER_HOST = $savedDockerHost } else { Remove-Item Env:DOCKER_HOST -ErrorAction SilentlyContinue }; Block 'Docker' 'docker_engine et dockerDesktopLinuxEngine indisponibles' }
    if ($dockerReady) {
        [void](Run-Native 'docker' @('compose', '--profile', 'access', 'config', '--quiet')); Pass 'Compose config'
        [void](Run-Native 'docker' @('compose', '--profile', 'access', 'build', 'access-service'))
        [void](Run-Native 'docker' @('compose', '--profile', 'access', 'up', '-d', '--wait', '--wait-timeout', '300', 'access-service')); Pass 'Build et déploiement Access Service'
    } else { Block 'Build et déploiement Access Service' 'dépend de Docker' }

    try { $health = Invoke-RestMethod -Uri 'http://127.0.0.1:8081/actuator/health' -TimeoutSec 10; if ($health.status -ne 'UP') { throw 'Actuator non UP.' }; Pass 'Actuator' } catch { Block 'Actuator' $_.Exception.Message }
    try { Invoke-RestMethod -Uri 'http://127.0.0.1:9090/realms/ard-al-khair/.well-known/openid-configuration' -TimeoutSec 10 | Out-Null; Pass 'OIDC discovery' } catch { Block 'OIDC discovery' $_.Exception.Message }
    try { Invoke-RestMethod -Uri 'http://127.0.0.1:8025/api/v1/messages' -TimeoutSec 10 | Out-Null; Pass 'Mailpit API' } catch { Block 'Mailpit API' $_.Exception.Message }

    $mavenRepo = Join-Path $root '.maven-codex-repo'
    try { [void](Run-Native 'cmd.exe' @('/c', '.\mvnw.cmd', '-B', '-ntp', "-Dmaven.repo.local=$mavenRepo", '-pl', 'services/access-service', '-am', 'clean', 'verify')); Pass 'Maven clean verify Access Service' } catch { Block 'Maven clean verify Access Service' $_.Exception.Message }

    $jacocoCsv = Join-Path $root 'services\access-service\target\site\jacoco\jacoco.csv'
    if (Test-Path -LiteralPath $jacocoCsv) {
        $rows = Import-Csv -LiteralPath $jacocoCsv; $coverage = @{}
        foreach ($name in @('Domaine', 'Application', 'Global')) {
            $selected = if ($name -eq 'Domaine') { @($rows | Where-Object { $_.PACKAGE -like 'ma.ardalkhair.access.domain*' }) } elseif ($name -eq 'Application') { @($rows | Where-Object { $_.PACKAGE -like 'ma.ardalkhair.access.application*' }) } else { @($rows) }
            $im = [int](($selected | Measure-Object INSTRUCTION_MISSED -Sum).Sum); $ic = [int](($selected | Measure-Object INSTRUCTION_COVERED -Sum).Sum); $lm = [int](($selected | Measure-Object LINE_MISSED -Sum).Sum); $lc = [int](($selected | Measure-Object LINE_COVERED -Sum).Sum)
            $instruction = if (($ic + $im) -gt 0) { [math]::Round(100 * $ic / ($ic + $im), 2) } else { 0 }; $line = if (($lc + $lm) -gt 0) { [math]::Round(100 * $lc / ($lc + $lm), 2) } else { 0 }
            $coverage[$name] = [pscustomobject]@{ Classes = $selected.Count; Instruction = $instruction; Line = $line }; Add-Result "COVERAGE $name instruction=$instruction% line=$line% classes=$($selected.Count)"
        }
        $thresholds = @{ Domaine = 90; Application = 85; Global = 80 }; $coverageOk = $true; foreach ($name in $thresholds.Keys) { if ($coverage[$name].Line -lt $thresholds[$name]) { $coverageOk = $false } }
        if ($coverageOk) { Pass 'JaCoCo thresholds' } else { Fail 'JaCoCo thresholds' 'seuils non atteints' }; Pass 'JaCoCo report'
    } else { Block 'JaCoCo report' 'jacoco.csv absent après cette exécution' }
} catch { Fail 'Finalize-AccessService' $_.Exception.Message }
finally {
    try { $header = @('# Access Service - execution consolidee', '', (Get-Date -Format 'yyyy-MM-ddTHH:mm:ssK'), ''); Set-Content -LiteralPath $report -Encoding UTF8 -Value ($header + @($results)); Write-Host "Rapport : $report" -ForegroundColor Cyan } catch { Write-Error "Impossible de générer le rapport : $($_.Exception.Message)"; $exitCode = 1 }
}
exit $exitCode
