#Requires -Version 5.1
$ErrorActionPreference = 'Stop'
. (Join-Path (Split-Path -Parent $PSScriptRoot) 'NativeValidation.ps1')
$java = Join-Path $env:USERPROFILE '.jdks\ms-21.0.11\bin\java.exe'
$fixture = Join-Path $PSScriptRoot 'NativeValidationFixture.java'
if (!(Test-Path -LiteralPath $java)) { throw 'JDK 21 introuvable.' }

function Assert-Equal {
    param($Expected, $Actual, [string]$Check)
    if ($Expected -cne $Actual) { throw "Validation echouee : $Check." }
    Write-Output "PASS $Check"
}
function Invoke-Fixture {
    param([string]$Mode, [string]$Argument, [string]$InputText)
    $argv = @($fixture, $Mode)
    if ($PSBoundParameters.ContainsKey('Argument')) { $argv += $Argument }
    if ($PSBoundParameters.ContainsKey('InputText')) {
        return Invoke-ValidationNative -FileName $java -NativeArguments $argv -StandardInput $InputText
    }
    return Invoke-ValidationNative -FileName $java -NativeArguments $argv
}

$stdout = Invoke-Fixture -Mode stdout
Assert-ValidationNativeSuccess -Label 'stdout' -Result $stdout
Assert-Equal 'standard-output' $stdout.Stdout.Trim() 'stdout, code 0'

$stderr = Invoke-Fixture -Mode stderr
Assert-ValidationNativeSuccess -Label 'stderr' -Result $stderr
Assert-Equal 'mailpit Pulling' $stderr.Stderr.Trim() 'stderr, code 0'
Assert-Equal 'Stop' ([string]$ErrorActionPreference) 'preference apres succes'

$failure = Invoke-Fixture -Mode failure
Assert-Equal 17 $failure.ExitCode 'code natif 17'
$message = $null
try { Assert-ValidationNativeSuccess -Label 'fixture' -Result $failure } catch { $message = $_.Exception.Message }
if ($message -notmatch '^fixture : FAIL \(code 17\)\. Port local deja utilise\.$') {
    throw 'Le diagnostic filtre attendu est absent.'
}
if ($message -match 'fixture-secret|fixture\.token\.secret') { throw 'Donnee sensible dans le diagnostic.' }
Write-Output 'PASS code non nul, diagnostic et absence de secret'
Assert-Equal 'Stop' ([string]$ErrorActionPreference) 'preference apres echec'

$backendRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..\..')).Path
$dockerfile = Get-Content -Raw (Join-Path $backendRoot 'services\access-service\Dockerfile')
$compose = Get-Content -Raw (Join-Path $backendRoot 'compose.yml')
if ($compose -notmatch '(?s)access-service:.*?healthcheck:.*?wget') { throw 'Le healthcheck Access Service ne correspond pas au runtime.' }
if ($dockerfile -notmatch '(?m)apt-get install -y --no-install-recommends wget') { throw 'Le runtime Access Service n installe pas wget requis par le healthcheck.' }
Write-Output 'PASS healthcheck Access Service et dependance wget'

$argument = 'C:\Dossier avec espaces\ "exemple" \'
$spaced = Invoke-Fixture -Mode argument -Argument $argument
Assert-ValidationNativeSuccess -Label 'argument' -Result $spaced
Assert-Equal $argument $spaced.Stdout 'arguments avec espaces, guillemets et antislash final'

$fixtureInput = 'line 1' + [char]10 + 'line 2'
$inputResult = Invoke-Fixture -Mode stdin -InputText $fixtureInput
Assert-ValidationNativeSuccess -Label 'stdin' -Result $inputResult
Assert-Equal $fixtureInput $inputResult.Stdout 'entree multiligne'

$command = Invoke-ValidationNative -FileName 'cmd.exe' -NativeArguments @('/d', '/s', '/c', 'echo cmd-ok')
Assert-ValidationNativeSuccess -Label 'cmd' -Result $command
Assert-Equal 'cmd-ok' $command.Stdout.Trim() 'commande batch avec arguments'

$nested = Split-Path -Parent $PSScriptRoot
Push-Location -LiteralPath $nested
try {
    $working = Invoke-Fixture -Mode directory
    Assert-ValidationNativeSuccess -Label 'directory' -Result $working
    Assert-Equal (Split-Path -Leaf $nested) $working.Stdout 'repertoire de travail'
} finally {
    Pop-Location
}
