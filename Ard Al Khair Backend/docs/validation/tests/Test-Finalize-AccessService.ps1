#Requires -Version 5.1
$ErrorActionPreference = 'Stop'
$native = Join-Path $PSScriptRoot '..\NativeValidation.ps1'
. (Resolve-Path $native)
$finalize = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot '..\Finalize-AccessService.ps1')

$ok = Invoke-ValidationNative -FileName 'cmd.exe' -NativeArguments @('/c', 'echo native-ok')
if ($ok.ExitCode -ne 0 -or $ok.Stdout -notmatch 'native-ok') { throw 'Native success regression failed.' }

$failed = Invoke-ValidationNative -FileName 'cmd.exe' -NativeArguments @('/c', 'exit 7')
if ($failed.ExitCode -ne 7) { throw 'Native exit-code regression failed.' }

$missing = $false
try { Invoke-ValidationNative -FileName 'does-not-exist-ard-validation.exe' -NativeArguments @() | Out-Null } catch { $missing = $true }
if (-not $missing) { throw 'Native start-error regression failed.' }

if ($finalize -notmatch "\{\{\.Server\.Version\}\}") { throw 'Docker format regression failed.' }
if ($finalize -match '\{\{\.ServerVersion\}\}') { throw 'Obsolete Docker format remains.' }
if ($finalize -notmatch 'finally\s*\{' -or $finalize -notmatch 'ACCESS_SERVICE_FINAL_RUN') { throw 'Report-finally regression failed.' }

Write-Host 'FINALIZE_SCRIPT_REGRESSIONS : PASS' -ForegroundColor Green
