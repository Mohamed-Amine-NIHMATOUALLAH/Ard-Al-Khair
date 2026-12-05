#Requires -Version 5.1
[CmdletBinding()]
param(
    [string]$BaseUri = 'http://localhost:9090',
    [string]$Realm = 'ard-al-khair',
    [string]$ClientId = 'ard-access-service',
    [string]$ClientSecret = $env:ACCESS_KEYCLOAK_CLIENT_SECRET,
    [string]$EnvFile = (Join-Path $PSScriptRoot '..\..\..\.env'),
    [Parameter(Mandatory=$true)][string]$Subject
)

$ErrorActionPreference = 'Stop'
$token = $null
function Import-LocalEnv([string]$Path) {
    if (-not (Test-Path -LiteralPath $Path)) { return }
    foreach ($line in Get-Content -LiteralPath $Path) {
        if ($line -match '^\s*([^#=]+?)\s*=\s*(.*)\s*$') {
            $name = $matches[1].Trim(); $value = $matches[2].Trim().Trim('"').Trim("'")
            if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name))) {
                [Environment]::SetEnvironmentVariable($name, $value, 'Process')
            }
        }
    }
}
function StatusCode($exception) {
    if ($exception.Exception.Response) { return [int]$exception.Exception.Response.StatusCode }
    return 0
}
try {
    Import-LocalEnv $EnvFile
    if ([string]::IsNullOrWhiteSpace($ClientSecret)) { $ClientSecret = [Environment]::GetEnvironmentVariable('ACCESS_KEYCLOAK_CLIENT_SECRET') }
    if ([string]::IsNullOrWhiteSpace($ClientSecret)) { throw 'ACCESS_KEYCLOAK_CLIENT_SECRET absent.' }
    $tokenResponse = Invoke-RestMethod -Method Post -Uri "$BaseUri/realms/$Realm/protocol/openid-connect/token" `
        -ContentType 'application/x-www-form-urlencoded' -Body @{
            grant_type='client_credentials'; client_id=$ClientId; client_secret=$ClientSecret
        } -TimeoutSec 15
    $token = $tokenResponse.access_token
    if ([string]::IsNullOrWhiteSpace($token)) { throw 'Jeton technique absent.' }
    Write-Host 'TOKEN_ENDPOINT : PASS (secret et token non affiches)' -ForegroundColor Green

    $part = $token.Split('.')[1].Replace('-','+').Replace('_','/')
    while ($part.Length % 4) { $part += '=' }
    $claims = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($part)) | ConvertFrom-Json
    $audience = @($claims.aud) -join ','
    $realmRoles = @($claims.realm_access.roles) -join ','
    $resourceRoles = @($claims.resource_access.'realm-management'.roles) -join ','
    $expires = [DateTimeOffset]::FromUnixTimeSeconds([int64]$claims.exp)
    Write-Host "TOKEN_CLAIMS : issuer=$($claims.iss); audience=$audience; client=$($claims.azp); scope=$($claims.scope); realm_roles=$realmRoles; management_roles=$resourceRoles; expires=$expires" -ForegroundColor DarkGray

    $headers = @{ Authorization = "Bearer $token" }
    $probes = @(
        @{ Name='ADMIN_REALM'; Uri="$BaseUri/admin/realms/$Realm" },
        @{ Name='ADMIN_USERS'; Uri="$BaseUri/admin/realms/$Realm/users?max=1" },
        @{ Name='ADMIN_SESSIONS'; Uri="$BaseUri/admin/realms/$Realm/users/$([Uri]::EscapeDataString($Subject))/sessions" }
    )
    $failed = $false
    foreach ($probe in $probes) {
        try {
            $response = Invoke-WebRequest -UseBasicParsing -Headers $headers -Uri $probe.Uri -TimeoutSec 15
            Write-Host "$($probe.Name) : PASS HTTP $([int]$response.StatusCode)" -ForegroundColor Green
        } catch {
            $status = StatusCode $_; $failed = $true
            $response = $_.Exception.Response
            $challenge = if ($response) { $response.Headers['WWW-Authenticate'] } else { $null }
            if ($challenge) { Write-Host "$($probe.Name) : challenge=$challenge" -ForegroundColor DarkGray }
            switch ($status) {
                401 { Write-Host "$($probe.Name) : FAIL HTTP 401 — token technique refuse par Admin API" -ForegroundColor Red }
                403 { Write-Host "$($probe.Name) : FAIL HTTP 403 — roles realm-management insuffisants" -ForegroundColor Red }
                404 { Write-Host "$($probe.Name) : FAIL HTTP 404 — sujet ou realm introuvable" -ForegroundColor Red }
                default { Write-Host "$($probe.Name) : BLOCKED HTTP $status" -ForegroundColor Yellow }
            }
        }
    }
    if ($failed) { exit 1 }
} finally {
    $token = $null
    $ClientSecret = $null
    Remove-Variable tokenResponse,headers -ErrorAction SilentlyContinue
}
