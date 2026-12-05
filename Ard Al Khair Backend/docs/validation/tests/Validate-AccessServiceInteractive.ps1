#Requires -Version 5.1
[CmdletBinding()]
param(
    [string]$Issuer = 'http://localhost:9090/realms/ard-al-khair',
    [string]$ApiBase = 'http://127.0.0.1:8081',
    [string]$RedirectHost = 'localhost',
    [int]$Port = 4200,
    [string]$ClientId = 'ard-frontend',
    [switch]$VerifierMailpit,
    [switch]$KeepBrowserOpen
)

$ErrorActionPreference = 'Stop'
$redirectUri = "http://$RedirectHost`:$Port/auth/callback"
$token = $null
$listener = $null

function New-CodeVerifier {
    $bytes = New-Object byte[] 48
    [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
    return [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+','-').Replace('/','_')
}
function ConvertTo-Base64Url([byte[]]$Bytes) {
    return [Convert]::ToBase64String($Bytes).TrimEnd('=').Replace('+','-').Replace('/','_')
}
function Get-Sha256Base64Url([string]$Value) {
    $sha = [Security.Cryptography.SHA256]::Create()
    try { return ConvertTo-Base64Url ($sha.ComputeHash([Text.Encoding]::ASCII.GetBytes($Value))) } finally { $sha.Dispose() }
}
function Assert-Status([string]$Name, [int]$Expected, [scriptblock]$Call) {
    try { & $Call; Write-Host "PASS $Name" -ForegroundColor Green }
    catch {
        $status = 0
        if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
        if ($status -eq $Expected) { Write-Host "PASS $Name (HTTP $status)" -ForegroundColor Green }
        else { throw "$Name : HTTP attendu $Expected, obtenu $status." }
    }
}
function Invoke-Api([string]$Method, [string]$Path, $Body = $null) {
    $headers = @{ Authorization = "Bearer $token" }
    $params = @{ Uri = "$ApiBase$Path"; Method = $Method; Headers = $headers; UseBasicParsing = $true; TimeoutSec = 30 }
    if ($null -ne $Body) { $params.ContentType = 'application/json'; $params.Body = ($Body | ConvertTo-Json -Depth 8 -Compress) }
    return Invoke-RestMethod @params
}
function Read-CallbackResponse($Context, [string]$Message) {
    $bytes = [Text.Encoding]::UTF8.GetBytes("<html><body><p>$Message</p><script>window.close()</script></body></html>")
    $Context.Response.ContentType = 'text/html; charset=utf-8'
    $Context.Response.ContentEncoding = [Text.Encoding]::UTF8
    $Context.Response.ContentLength64 = $bytes.Length
    $Context.Response.OutputStream.Write($bytes, 0, $bytes.Length)
    $Context.Response.Close()
}

try {
    $configuration = Invoke-RestMethod "$Issuer/.well-known/openid-configuration" -TimeoutSec 15
    $verifier = New-CodeVerifier
    $challenge = Get-Sha256Base64Url $verifier
    $state = New-CodeVerifier
    $listener = New-Object Net.HttpListener
    $listener.Prefixes.Add("http://$RedirectHost`:$Port/")
    $listener.Start()
    $query = [Uri]::EscapeDataString($redirectUri)
    $auth = "$($configuration.authorization_endpoint)?client_id=$([Uri]::EscapeDataString($ClientId))&redirect_uri=$query&response_type=code&scope=openid%20profile%20email&code_challenge=$challenge&code_challenge_method=S256&state=$state"
    Write-Host 'Ouverture du navigateur pour Authorization Code + PKCE S256...' -ForegroundColor Cyan
    Start-Process $auth
    $context = $listener.GetContext()
    $code = $context.Request.QueryString['code']
    $returnedState = $context.Request.QueryString['state']
    if (!$code -or $returnedState -ne $state) { Read-CallbackResponse $context 'Échec de validation state.'; throw 'Réponse OIDC invalide.' }
    Read-CallbackResponse $context 'Authentification terminée. Vous pouvez fermer cette fenêtre.'
    $form = @{ grant_type='authorization_code'; client_id=$ClientId; redirect_uri=$redirectUri; code=$code; code_verifier=$verifier }
    $tokenResponse = Invoke-RestMethod -Uri $configuration.token_endpoint -Method Post -Body $form -ContentType 'application/x-www-form-urlencoded' -TimeoutSec 30
    $token = $tokenResponse.access_token
    if (!$token) { throw 'Aucun access token reçu.' }
    $claims = $token.Split('.')[1].Replace('-','+').Replace('_','/')
    while ($claims.Length % 4) { $claims += '=' }
    $jwt = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($claims)) | ConvertFrom-Json
    if ($jwt.iss -ne $Issuer) { throw 'Issuer JWT inattendu.' }
    if ([DateTimeOffset]::FromUnixTimeSeconds([int64]$jwt.exp) -le [DateTimeOffset]::UtcNow) { throw 'JWT expiré.' }
    if (@($jwt.aud) -notcontains 'ard-access-service') { throw 'Audience JWT inattendue.' }
    Write-Host 'PASS JWT issuer, audience et expiration' -ForegroundColor Green

    # Le compte Keycloak n'est pas automatiquement un compte métier PostgreSQL.
    # L'inscription idempotente doit précéder toute lecture de /me/status.
    $registration = Invoke-Api 'POST' '/api/v1/accounts/registration'
    Write-Host "PASS provisionnement métier agriculteur ($($registration.statut))" -ForegroundColor Green
    $profile = Invoke-Api 'GET' '/api/v1/accounts/me/status'
    Write-Host 'PASS statut du compte authentifié' -ForegroundColor Green
    Assert-Status 'Profil anonyme' 401 { Invoke-RestMethod "$ApiBase/api/v1/accounts/me" -TimeoutSec 15 }
    Assert-Status 'Administration anonyme' 401 { Invoke-RestMethod "$ApiBase/api/v1/accounts" -TimeoutSec 15 }
    $null = Invoke-Api 'GET' '/api/v1/accounts/me'
    Write-Host 'PASS consultation du profil' -ForegroundColor Green
    $sessions = Invoke-Api 'GET' '/api/v1/accounts/me/sessions'
    Write-Host 'PASS consultation des sessions' -ForegroundColor Green
    if ($VerifierMailpit) {
        $ready = Invoke-RestMethod 'http://127.0.0.1:8025/readyz' -TimeoutSec 15
        if ($ready -ne 'OK' -and $ready.status -ne 'ok') { throw 'Mailpit non prêt.' }
        Write-Host 'PASS Mailpit readiness' -ForegroundColor Green
    }
    Write-Host 'VALIDATION BACKEND INTERACTIVE : PASS' -ForegroundColor Green
    Write-Host 'Aucun token, secret ou mot de passe n a ete affiche ou persiste.'
} finally {
    if ($listener) {
        try { $listener.Stop() } catch [ObjectDisposedException] { }
        try { $listener.Close() } catch [ObjectDisposedException] { }
    }
    $token = $null
    if (!$KeepBrowserOpen) { Remove-Variable verifier,challenge,state,code,tokenResponse,jwt,profile,sessions,registration -ErrorAction SilentlyContinue }
}
