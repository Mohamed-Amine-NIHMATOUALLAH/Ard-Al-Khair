#Requires -Version 5.1
[CmdletBinding(SupportsShouldProcess, ConfirmImpact = 'High')]
param(
    [Parameter(Mandatory = $true)]
    [ValidatePattern('^[A-Za-z][A-Za-z0-9._-]{2,63}$')]
    [string]$AcrMfaAttendu
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'NativeValidation.ps1')
$VerbosePreference = 'SilentlyContinue'
if (!$PSCmdlet.ShouldProcess('ARD AL KHAIR local', 'Initialiser le premier administrateur metier')) { return }

$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$issuer = 'http://localhost:9090/realms/ard-al-khair'
$secret = Read-Host 'Access token recent du candidat MFA' -AsSecureString
$pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
try {
    $token = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    $headers = @{ Authorization = 'Bearer ' + $token }
    $request = @{ Headers = $headers; MaximumRedirection = 0; TimeoutSec = 12 }
    try {
        $null = Invoke-WebRequest @request -UseBasicParsing -Uri 'http://127.0.0.1:8081/api/v1/accounts/me'
        $identity = Invoke-RestMethod @request -Uri "$issuer/protocol/openid-connect/userinfo"
        $parts = $token.Split('.')
        if ($parts.Count -ne 3) { throw 'Format inattendu.' }
        $payload = $parts[1].Replace('-', '+').Replace('_', '/')
        $payload += '=' * ((4 - ($payload.Length % 4)) % 4)
        $claims = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($payload)) | ConvertFrom-Json
    } catch {
        throw 'Le jeton et le compte actif doivent etre verifies par Access Service et Keycloak.'
    }

    $now = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    $authTime = 0L
    $expiry = 0L
    $hasTime = [long]::TryParse([string]$claims.auth_time, [ref]$authTime)
    $hasExpiry = [long]::TryParse([string]$claims.exp, [ref]$expiry)
    if ($claims.iss -cne $issuer -or $claims.azp -cne 'ard-frontend' -or
        $claims.acr -cne $AcrMfaAttendu -or !$hasTime -or !$hasExpiry -or $expiry -le $now -or
        $authTime -gt $now -or $authTime -lt ($now - 300) -or
        [string]::IsNullOrWhiteSpace($claims.sub) -or $identity.sub -cne $claims.sub -or
        $identity.email_verified -isnot [bool] -or !$identity.email_verified) {
        throw 'Preuve de MFA recente et identite Keycloak verifiee requises.'
    }

    $issuerB64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($issuer))
    $subjectB64 = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes($claims.sub))
} finally {
    $request = $null
    $token = $null
    $headers = $null
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    $secret.Dispose()
}

$correlation = [Guid]::NewGuid()
$sql = @"
\set ON_ERROR_STOP on
select bootstrap_first_administrator(
    convert_from(decode('$issuerB64','base64'),'UTF8'),
    convert_from(decode('$subjectB64','base64'),'UTF8'),
    '$correlation'::uuid);
"@
Push-Location -LiteralPath $root
try {
    $arguments = @('compose', '--profile', 'access', 'exec', '-T', 'postgres', 'sh', '-c',
        'PGPASSWORD=$ACCESS_DB_PASSWORD exec psql -XqAtw -h 127.0.0.1 -U ard_access_user -d ard_access_db')
    $bootstrap = Invoke-ValidationNative -FileName 'docker.exe' -NativeArguments $arguments -StandardInput ($sql + [Environment]::NewLine)
    Assert-ValidationNativeSuccess -Label 'Bootstrap' -Result $bootstrap
    $result = $bootstrap.Stdout.Trim()
    if ($result -notin @('INITIALIZED', 'ALREADY_INITIALIZED')) {
        throw 'Bootstrap refuse. Verifier le compte cible, Flyway V6 et la presence d un autre administrateur.'
    }
    Write-Output "Bootstrap : $result"
    if ($result -eq 'INITIALIZED') { Write-Output "Correlation : $correlation" }
} finally {
    Pop-Location
}
