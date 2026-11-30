#Requires -Version 5.1
$ErrorActionPreference = 'Stop'
$VerbosePreference = 'SilentlyContinue'

function Invoke-SecurityProbe {
    param([string]$Path, [hashtable]$Headers, [string]$Method = 'GET', [string]$Body)
    $request = @{
        Uri = "http://127.0.0.1:8081$Path"
        Headers = $Headers
        TimeoutSec = 15
        MaximumRedirection = 0
        UseBasicParsing = $true
        Method = $Method
    }
    if ($PSBoundParameters.ContainsKey('Body')) {
        $request.Body = $Body
        $request.ContentType = 'application/json'
    }
    try {
        $response = Invoke-WebRequest @request
        return [pscustomobject]@{ Status = [int]$response.StatusCode; Content = $response.Content }
    } catch {
        if (!$_.Exception.Response) { throw 'Sonde de securite locale indisponible.' }
        return [pscustomobject]@{ Status = [int]$_.Exception.Response.StatusCode; Content = $null }
    }
}

function Test-RealToken {
    param([string]$Label, [string]$Role, [string]$Statut, [int]$CodeAdministration, [switch]$RefuserEscalade)
    $secret = Read-Host "Access token Keycloak du compte de test $Label" -AsSecureString
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secret)
    try {
        $headers = @{ Authorization = 'Bearer ' + [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
        $selfStatus = Invoke-SecurityProbe -Path '/api/v1/accounts/me/status' -Headers $headers
        if ($selfStatus.Status -ne 200 -or ($selfStatus.Content | ConvertFrom-Json).statut -ne $Statut) {
            throw "$Label : statut de compte inattendu."
        }
        $profile = Invoke-SecurityProbe -Path '/api/v1/accounts/me' -Headers $headers
        if ($Statut -eq 'ACTIF') {
            if ($profile.Status -ne 200 -or ($profile.Content | ConvertFrom-Json).role -ne $Role) {
                throw "$Label : role du compte de test inattendu."
            }
        } elseif ($profile.Status -ne 403) {
            throw "$Label : le profil du compte inactif devrait etre refuse."
        }
        $admin = Invoke-SecurityProbe -Path '/api/v1/accounts?taille=1' -Headers $headers
        if ($admin.Status -ne $CodeAdministration) {
            throw "$Label : lecture administrative HTTP $($admin.Status), attendu $CodeAdministration."
        }
        if ($RefuserEscalade) {
            $attempt = Invoke-SecurityProbe -Path '/api/v1/accounts/register' -Headers $headers -Method POST -Body '{"role":"ADMINISTRATEUR"}'
            if ($attempt.Status -ne 400) { throw "$Label : attribution privilegiee non refusee." }
        }
        Write-Output "$Label : PASS"
    } finally {
        $headers = $null
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
        $secret.Dispose()
    }
}

Test-RealToken -Label 'administrateur sans MFA' -Role ADMINISTRATEUR -Statut ACTIF -CodeAdministration 403
Test-RealToken -Label 'administrateur avec MFA' -Role ADMINISTRATEUR -Statut ACTIF -CodeAdministration 200
Test-RealToken -Label 'ancien jeton de l administrateur bloque' -Role ADMINISTRATEUR -Statut BLOQUE -CodeAdministration 403
Test-RealToken -Label 'conseiller actif' -Role CONSEILLER_AGRICOLE -Statut ACTIF -CodeAdministration 403
Test-RealToken -Label 'agriculteur actif' -Role AGRICULTEUR -Statut ACTIF -CodeAdministration 403 -RefuserEscalade
