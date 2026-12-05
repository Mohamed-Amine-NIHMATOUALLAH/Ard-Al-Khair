#Requires -Version 5.1
[CmdletBinding()]
param([switch]$VerifierJwtKeycloak, [switch]$VerifierSmtpLocal)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'NativeValidation.ps1')
$root = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
Push-Location -LiteralPath $root
try {
    $env:JAVA_HOME = Join-Path $env:USERPROFILE '.jdks\ms-21.0.11'
    if (!(Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe'))) {
        throw 'JDK 21 introuvable.'
    }
    function Invoke-DockerStep {
        param([string]$Label, [string[]]$Arguments)
        $result = Invoke-ValidationNative -FileName 'docker.exe' -NativeArguments $Arguments
        if ($result.ExitCode -ne 0 -and $Label -eq 'Access Service') {
            $logs = Invoke-ValidationNative -FileName 'docker.exe' -NativeArguments @('compose','--profile','access','logs','--no-color','--tail','120','access-service')
            $filtered = Get-ValidationNativeDiagnostic -Stdout $logs.Stdout -Stderr $logs.Stderr
            Write-Output "Diagnostic filtre Access Service : $filtered"
            if ($logs.Stdout) { ($logs.Stdout -split "`r?`n" | Where-Object { $_ -match '(?i)(ERROR|WARN|Flyway|migration|exception|failed|refused|does not exist)' } | Select-Object -Last 20) | ForEach-Object { Write-Output (($_ -replace '(?i)(password|secret|token|authorization|bearer)\s*[:=]\s*[^\s,;]+','$1=[redacted]')) } }
        }
        Assert-ValidationNativeSuccess -Label $Label -Result $result
        Write-Output "$Label : PASS"
    }

    Invoke-DockerStep 'Docker Engine' @('info', '--format', '{{.ServerVersion}}')
    if (!(Test-Path -LiteralPath '.env')) { throw 'Fichier local .env requis.' }
    Invoke-DockerStep 'Configuration Compose' @('compose', '--profile', 'access', 'config', '--quiet')
    if ($VerifierSmtpLocal) {
        Invoke-DockerStep 'Mailpit' @('compose', '--profile', 'mail-test', 'up', '-d', '--wait', '--wait-timeout', '120', 'mailpit')
        $probe = Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:8025/readyz' -TimeoutSec 10
        if ($probe.StatusCode -ne 200) { throw 'Readiness Mailpit : FAIL.' }
        Write-Output 'Readiness Mailpit : PASS'
        Write-Output 'Livraison des scenarios email : NON EXECUTE (voir le guide du realm)'
    }
    Invoke-DockerStep 'PostgreSQL' @('compose', '--profile', 'access', 'up', '-d', '--wait', '--wait-timeout', '180', 'postgres')

    $pgProbe = @'
set -eu
export LC_ALL=C
check_database() {
    user=$1
    own=$2
    other=$3
    password=$4
    result=$(PGPASSWORD=$password psql -Xqw -h 127.0.0.1 -U "$user" -d "$own" -Atc "
        select current_user = pg_get_userbyid(datdba)
          and not exists (select 1 from pg_roles where rolname=current_user and (rolsuper or rolcreatedb or rolcreaterole))
          and has_schema_privilege(current_user, 'public', 'USAGE')
          and has_schema_privilege(current_user, 'public', 'CREATE')
          and not has_database_privilege(current_user, '$other', 'CONNECT')
          and not exists (
              select 1 from pg_database d, aclexplode(coalesce(d.datacl, acldefault('d', d.datdba))) a
               where d.datname in ('$own', '$other') and a.grantee=0 and a.privilege_type='CONNECT')
        from pg_database where datname=current_database()" 2>/dev/null)
    [ "$result" = t ] || return 1
    if result=$(PGPASSWORD=$password psql -Xqw -h 127.0.0.1 -U "$user" -d "$other" -Atc 'select 1' 2>&1); then
        return 1
    fi
    case "$result" in
        *'permission denied for database'*) return 0 ;;
        *) return 1 ;;
    esac
}
check_database ard_access_user ard_access_db keycloak_db "$ACCESS_DB_PASSWORD"
check_database keycloak_user keycloak_db ard_access_db "$KEYCLOAK_DB_PASSWORD"
exit 0
'@
    $probeResult = Invoke-ValidationNative -FileName 'docker.exe' -NativeArguments @(
        'compose', '--profile', 'access', 'exec', '-T', 'postgres', 'sh', '-s'
    ) -StandardInput (($pgProbe -replace [char]13, '') + [char]10)
    Assert-ValidationNativeSuccess -Label 'Isolation des bases PostgreSQL' -Result $probeResult
    Write-Output 'Isolation PostgreSQL et refus croises : PASS'

    Invoke-DockerStep 'Keycloak' @('compose', '--profile', 'access', 'up', '-d', '--wait', '--wait-timeout', '300', 'keycloak')
    $issuer = 'http://localhost:9090/realms/ard-al-khair'
    $oidc = Invoke-RestMethod -Uri "$issuer/.well-known/openid-configuration" -TimeoutSec 15
    if ($oidc.issuer -ne $issuer -or $oidc.jwks_uri -ne "$issuer/protocol/openid-connect/certs") {
        throw 'Metadonnees OpenID Connect inattendues.'
    }
    $jwks = Invoke-RestMethod -Uri $oidc.jwks_uri -TimeoutSec 15
    if (!($jwks.keys | Where-Object { $_.kty -eq 'RSA' -and $_.use -eq 'sig' })) {
        throw 'Aucune cle RSA de signature annoncee.'
    }
    Write-Output 'Emetteur OIDC et JWKS : PASS'

    Invoke-DockerStep 'Image Access Service' @('compose', '--profile', 'access', 'build', 'access-service')
    Invoke-DockerStep 'Access Service' @('compose', '--profile', 'access', 'up', '-d', '--wait', '--wait-timeout', '300', 'access-service')
    $user = Invoke-ValidationNative -FileName 'docker.exe' -NativeArguments @(
        'compose', '--profile', 'access', 'exec', '-T', 'access-service', 'id', '-u')
    Assert-ValidationNativeSuccess -Label 'UID Access Service' -Result $user
    if ($user.Stdout.Trim() -ne '10001') { throw 'UID Access Service inattendu.' }
    Write-Output 'UID du conteneur : PASS'
    $health = Invoke-RestMethod -Uri 'http://127.0.0.1:8081/actuator/health' -TimeoutSec 15
    if ($health.status -ne 'UP') { throw 'Actuator Health : FAIL.' }
    $null = Invoke-RestMethod -Uri 'http://127.0.0.1:8081/v3/api-docs' -TimeoutSec 15
    Write-Output 'Actuator et OpenAPI : PASS'
    $statusUrl = 'http://127.0.0.1:8081/api/v1/accounts/me/status'
    function Assert-AnonymousRejected {
        param([string]$Uri, [string]$Method = 'GET')
        $result = Invoke-ValidationNative -FileName 'curl.exe' -NativeArguments @(
            '--noproxy', '*', '--max-time', '10', '--silent', '--show-error', '--output', 'NUL',
            '--write-out', '%{http_code}', '--request', $Method, $Uri)
        Assert-ValidationNativeSuccess -Label 'Sonde anonyme' -Result $result
        if ($result.Stdout.Trim() -ne '401') { throw "Refus HTTP 401 attendu pour $Uri." }
    }

    Assert-AnonymousRejected -Uri $statusUrl
    foreach ($path in @('/api/v1/accounts', '/api/v1/roles', '/api/v1/permissions')) {
        Assert-AnonymousRejected -Uri "http://127.0.0.1:8081$path"
    }
    Assert-AnonymousRejected -Uri 'http://127.0.0.1:8081/api/v1/accounts/me/email-change' -Method 'POST'
    Assert-AnonymousRejected -Uri 'http://127.0.0.1:8081/api/v1/accounts/me/email-change/confirm' -Method 'POST'
    Write-Output 'Refus anonyme sur profil, administration et changement email : PASS'

    if ($VerifierJwtKeycloak) {
        $secureToken = Read-Host 'JWT access-token deja emis par Keycloak pour ard-frontend' -AsSecureString
        $tokenPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureToken)
        try {
            $headers = @{ Authorization = 'Bearer ' + [Runtime.InteropServices.Marshal]::PtrToStringBSTR($tokenPointer) }
            try {
                $response = Invoke-WebRequest -UseBasicParsing -Uri $statusUrl -Headers $headers -MaximumRedirection 0 -TimeoutSec 15
                $httpCode = [int]$response.StatusCode
            } catch {
                if (!$_.Exception.Response) { throw 'Sonde JWT reelle : echec HTTP.' }
                $httpCode = [int]$_.Exception.Response.StatusCode
            }
            if ($httpCode -notin @(200, 404)) { throw "Sonde JWT reelle : FAIL (HTTP $httpCode)." }
            Write-Output 'JWT reel et client frontend : PASS'
        } finally {
            $headers = $null
            [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($tokenPointer)
            $secureToken.Dispose()
        }
    } else {
        Write-Output 'JWT reel pour ard-frontend : NON EXECUTE'
    }

    $flywayProbe = @'
set -eu
export PGPASSWORD=$ACCESS_DB_PASSWORD
value=$(psql -Xqw -h 127.0.0.1 -U ard_access_user -d ard_access_db -Atc "select count(*) from flyway_schema_history where version in ('1','2','3','4','5','6','7') and success" 2>/dev/null)
[ "$value" = 7 ]
exit $?
'@
    $probeResult = Invoke-ValidationNative -FileName 'docker.exe' -NativeArguments @(
        'compose', '--profile', 'access', 'exec', '-T', 'postgres', 'sh', '-s'
    ) -StandardInput (($flywayProbe -replace [char]13, '') + [char]10)
    Assert-ValidationNativeSuccess -Label 'Historique Flyway' -Result $probeResult
    Write-Output 'Migrations Flyway V1 a V7 : PASS'

    $maven = Invoke-ValidationNative -FileName 'cmd.exe' -NativeArguments @(
        '/d', '/s', '/c', 'mvnw.cmd -B -ntp clean verify')
    foreach ($line in ($maven.Stdout -split '\r?\n')) {
        if ($line -match '\bTests run: \d+, Failures: \d+, Errors: \d+, Skipped: \d+') {
            Write-Output $Matches[0]
        }
    }
    Assert-ValidationNativeSuccess -Label 'Maven clean verify' -Result $maven
    Write-Output 'Maven clean verify : PASS'
    $state = Invoke-ValidationNative -FileName 'docker.exe' -NativeArguments @(
        'compose', '--profile', 'access', '--profile', 'mail-test', 'ps',
        '--format', '{{.Service}} {{.State}} {{.Health}}')
    Assert-ValidationNativeSuccess -Label 'Etat des conteneurs' -Result $state
    foreach ($line in ($state.Stdout -split '\r?\n')) {
        if ($line -match '^(postgres|keycloak|access-service|mailpit) (running|exited|created|restarting|paused|dead)( (healthy|unhealthy|starting))?\s*$') {
            Write-Output $line.Trim()
        }
    }

} finally {
    Pop-Location
}
