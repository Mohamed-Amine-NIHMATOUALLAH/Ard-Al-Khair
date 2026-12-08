#Requires -Version 5.1
[CmdletBinding()]
param(
    [string]$JavaHome = (Join-Path $env:USERPROFILE '.jdks\ms-21.0.11'),
    [string]$MavenRepository,
    [string]$MavenSettings,
    [string]$MavenCacheTail,
    [string]$OutputDirectory = [IO.Path]::GetTempPath(),
    [Security.SecureString]$AccessToken,
    [Security.SecureString]$ExpiredToken,
    [switch]$NonInteractive
)
$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'NativeValidation.ps1')
$backend = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$repo = Split-Path -Parent $backend
$name = Split-Path -Leaf $backend
$envFile = Join-Path $backend '.env'
$id = (Get-Date -Format 'yyyyMMdd-HHmmss') + '-' + [guid]::NewGuid().ToString('N').Substring(0,8)
$proof = (New-Item -ItemType Directory -Path (Join-Path $OutputDirectory "ard-cloud-$id") -Force).FullName
$stage = (New-Item -ItemType Directory -Path (Join-Path ([IO.Path]::GetTempPath()) "ard-source-$id")).FullName
$modules = @('config-server','discovery-server','api-gateway')
$expected = @{ 'config-server'=8; 'discovery-server'=4; 'api-gateway'=17 }
$results = [ordered]@{}
$details = New-Object 'System.Collections.Generic.List[string]'
foreach ($step in @('Java','Maven','Docker','Instantane','Compose Access','Compose Cloud','Tests Cloud','Tests Access',
        'Couverture Access','Images','Demarrage','Config Server','Eureka','Gateway et CORS','JWT et permissions')) {
    $results[$step] = 'NON EXECUTE'
}
function Record($Step,$Status,$Detail='') {
    $results[$Step]=$Status
    if ($Detail) { $details.Add("$Step - $Detail") }
    Write-Host "$Status $Step $Detail"
}
function Check($Step,[scriptblock]$Action) {
    try { & $Action; Record $Step PASS }
    catch {
        $message=$_.Exception.Message
        $safe=if ($message.StartsWith('Validation:')) { $message.Substring(11) } else { 'Erreur de validation.' }
        Record $Step FAIL $safe
    }
}
function Native([string]$File,[string[]]$ArgsList,[string]$Log='') {
    $r=Invoke-ValidationNative -FileName $File -NativeArguments $ArgsList
    $diagnostic=Get-ValidationNativeDiagnostic $r.Stdout $r.Stderr
    if ($Log) {
        $lines=@("ExitCode=$($r.ExitCode)")
        if ($r.ExitCode) { $lines+=$diagnostic }
        $lines+=@([regex]::Matches($r.Stdout,'(?m)^\[INFO\] (?:BUILD (?:SUCCESS|FAILURE)|Tests run: \d+, Failures: \d+, Errors: \d+, Skipped: \d+)\s*$') | ForEach-Object {$_.Value.Trim()})
        Set-Content -LiteralPath (Join-Path $proof "$Log.log") -Value $lines -Encoding UTF8
    }
    if ($r.ExitCode) { throw "Validation:code $($r.ExitCode). $diagnostic" }
    return $r
}
function Maven([string[]]$ArgsList,[string]$Log) { Native 'cmd.exe' (@('/d','/c','.\mvnw.cmd')+$mavenOptions+$ArgsList) $Log }
function Compose([string[]]$ArgsList,[string]$Log='') { Native 'docker.exe' ($composeArgs+$ArgsList) $Log }
function Save-Tests([string]$Module,[int]$Count,[bool]$Integration) {
    $target="services/$Module/target"
    $dest=Join-Path $proof $Module
    $null=New-Item -ItemType Directory -Path $dest -Force
    $groups=@('surefire')
    if ($Integration) { $groups+='failsafe' }
    $total=0
    $failed=0
    $missing=@()
    foreach ($group in $groups) {
        $reports=@(Get-ChildItem "$target/$group-reports/TEST-*.xml" -ErrorAction SilentlyContinue)
        if (!$reports.Count) { $missing+=$group }
        foreach ($item in $reports) {
            [xml]$xml=Get-Content -LiteralPath $item.FullName -Raw
            $suite=$xml.testsuite
            $total+=[int]$suite.tests
            $failed+=[int]$suite.failures+[int]$suite.errors+[int]$suite.skipped
            foreach ($node in @($xml.SelectNodes('//properties|//system-out|//system-err'))) { $null=$node.ParentNode.RemoveChild($node) }
            foreach ($node in @($xml.SelectNodes('//error|//failure|//skipped'))) { $node.RemoveAll() }
            $xml.Save((Join-Path $dest "$group-$($item.Name)"))
        }
    }
    $details.Add("$Module - $total tests rapportes, $failed echecs, erreurs ou ignores.")
    if ($missing.Count -or $failed -or $total -ne $Count) { throw "Validation:$Module attend $Count tests reussis. Rapports manquants $($missing -join ',')." }
}
function Save-Coverage($Module) {
    $site="services/$Module/target/site/jacoco"
    foreach ($file in @('jacoco.xml','jacoco.csv','index.html')) {
        if (!(Test-Path -LiteralPath "$site/$file")) { throw "Validation:rapport JaCoCo incomplet pour $Module." }
    }
    $dest=Join-Path $proof $Module
    $null=New-Item -ItemType Directory -Path $dest -Force
    Copy-Item -LiteralPath $site -Destination $dest -Recurse
}
function Http($Path,[int]$Expected,[hashtable]$Headers=@{},$Method='GET',$Body='') {
    $request=@{Uri="http://127.0.0.1:8080$Path"; Method=$Method; Headers=$Headers; TimeoutSec=12; UseBasicParsing=$true; MaximumRedirection=0}
    if ($Body) { $request.Body=$Body; $request.ContentType='application/json' }
    $response=$null
    try { $response=Invoke-WebRequest @request; $code=[int]$response.StatusCode }
    catch {
        if (!$_.Exception.Response) { throw "Validation:passerelle inaccessible sur $Path." }
        $code=[int]$_.Exception.Response.StatusCode
    }
    if ($code -ne $Expected) { throw "Validation:$Method $Path HTTP $code, attendu $Expected." }
    $details.Add("$Method $Path HTTP $code")
    return $response
}
function Jwt-Claims([string]$Token) {
    $parts=$Token.Split('.')
    if ($parts.Count -ne 3) { throw 'Validation:format JWT inattendu.' }
    $payload=$parts[1].Replace('-','+').Replace('_','/')
    $payload=$payload.PadRight($payload.Length + ((4 - ($payload.Length % 4)) % 4),'=')
    [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($payload)) | ConvertFrom-Json
}
function Direct-Access([string]$Token,[int]$Expected) {
    # Token data travels on stdin and is never recorded in the command line or the evidence.
    $probe=@'
IFS= read -r token
wget -S -O /dev/null --header="Authorization: Bearer $token" http://127.0.0.1:8081/api/v1/accounts/me/status 2>&1 |
  awk '/HTTP\/[0-9.]+ [0-9]+/{code=$2} END{print code}'
'@
    $result=Invoke-ValidationNative -FileName docker.exe -NativeArguments ($composeArgs+@('exec','-T','access-service','sh','-ec',$probe)) -StandardInput ($Token+[char]10)
    if ($result.ExitCode -or $result.Stdout.Trim() -ne [string]$Expected) { throw 'Validation:statut du JWT inattendu directement dans Access.' }
    $details.Add("Access direct - HTTP $Expected")
}
function Plain([Security.SecureString]$Secret) {
    $pointer=[Runtime.InteropServices.Marshal]::SecureStringToBSTR($Secret)
    try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer) }
}

$keys=@('JAVA_HOME','Path','DOCKER_HOST','DOCKER_CONTEXT','SPRING_CLOUD_CONFIG_ENABLED','EUREKA_CLIENT_ENABLED','CONFIG_SERVER_PASSWORD','EUREKA_PASSWORD')
$saved=@{}
foreach ($key in $keys) { $saved[$key]=[Environment]::GetEnvironmentVariable($key,'Process') }
$mavenOptions=@('-B','-ntp')
if ($MavenRepository) { $mavenOptions+="-Dmaven.repo.local=$MavenRepository" }
if ($MavenSettings) { $mavenOptions+=@('-s',$MavenSettings) }
if ($MavenCacheTail) { $mavenOptions+="-Dmaven.repo.local.tail=$MavenCacheTail" }
Push-Location -LiteralPath $backend
try {
    Check 'Java' {
        $env:JAVA_HOME=$JavaHome
        $env:Path="$(Join-Path $JavaHome 'bin');$env:Path"
        $r=Native (Join-Path $JavaHome 'bin/java.exe') @('-version') 'java'
        if (($r.Stdout+$r.Stderr) -notmatch 'version "21[."]') { throw 'Validation:JDK 21 requis.' }
    }
    if ($results.Java -eq 'PASS') {
        Check 'Maven' {
            $r=Maven @('-version') 'maven-version'
            if ($r.Stdout -notmatch 'Apache Maven 3\.10\.2\b') { throw 'Validation:Wrapper Maven 3.10.2 attendu.' }
        }
    }
    $docker=$false
    $cli=Get-Command docker.exe -ErrorAction SilentlyContinue
    if ($cli) {
        $env:DOCKER_CONTEXT=$null
        $endpoints=@('npipe:////./pipe/docker_engine','npipe:////./pipe/dockerDesktopLinuxEngine')
        if ($saved.DOCKER_HOST -like 'npipe:*') { $endpoints=@($saved.DOCKER_HOST)+$endpoints }
        foreach ($endpoint in ($endpoints | Select-Object -Unique)) {
            $env:DOCKER_HOST=$endpoint
            $r=Invoke-ValidationNative -FileName docker.exe -NativeArguments @('info','--format','{{.OSType}} {{.ServerVersion}}')
            if (!$r.ExitCode -and $r.Stdout -match '^\s*linux\s+\d') { $docker=$true; Record 'Docker' PASS $endpoint; break }
            $details.Add("$endpoint - $(Get-ValidationNativeDiagnostic $r.Stdout $r.Stderr)")
        }
    }
    if (!$docker) { Record 'Docker' BLOCKED 'Aucun moteur Docker Linux accessible.'; $env:DOCKER_HOST=$saved.DOCKER_HOST; $env:DOCKER_CONTEXT=$saved.DOCKER_CONTEXT }
    $snapshot=Join-Path $stage $name
    Check 'Instantane' {
        $git=@("--git-dir=$repo\.git")
        $r=Native git.exe ($git+@('rev-parse','access-service-v1.0.0^{commit}'))
        if ($r.Stdout.Trim() -ne '2ce67fbfd4314b843d51c45f4c8cbc64f0a78585') { throw 'Validation:tag Access historique inattendu.' }
        $archive=Join-Path $stage 'base.zip'
        $null=Native git.exe ($git+@('archive','--format=zip',"--output=$archive",'access-service-v1.0.0','--',$name))
        Expand-Archive -LiteralPath $archive -DestinationPath $stage
        foreach ($file in @('.dockerignore','pom.xml','compose.yml','compose.cloud.yml','.env.example','services/access-service/pom.xml',
                'services/access-service/Dockerfile','services/access-service/src/main/resources/application-cloud.yml')) {
            Copy-Item -LiteralPath (Join-Path $backend $file) -Destination (Join-Path $snapshot $file) -Force
        }
        foreach ($module in $modules) {
            $dest=New-Item -ItemType Directory -Path (Join-Path $snapshot "services/$module")
            foreach ($entry in @('pom.xml','Dockerfile','src')) {
                Copy-Item -LiteralPath (Join-Path $backend "services/$module/$entry") -Destination $dest.FullName -Recurse
            }
        }
        $path=Join-Path $snapshot 'pom.xml'
        [xml]$pom=Get-Content -LiteralPath $path -Raw
        foreach ($profile in @($pom.SelectNodes("//*[local-name()='profile'][*[local-name()='id']='parcel-development']"))) {
            $null=$profile.ParentNode.RemoveChild($profile)
        }
        if ($pom.SelectNodes("//*[local-name()='module' and contains(.,'parcel-service')]").Count -or
            (Test-Path (Join-Path $snapshot 'services/parcel-service'))) { throw 'Validation:Parcel present dans la livraison.' }
        foreach ($module in $modules) {
            if (!$pom.SelectSingleNode("/*[local-name()='project']/*[local-name()='modules']/*[local-name()='module' and .='services/$module']")) {
                throw "Validation:module absent du POM, $module."
            }
        }
        $pom.Save($path)
        $details.Add("Instantane de livraison - $snapshot")
    }
    if ($results.Instantane -ne 'PASS') { throw 'Validation:instantane indisponible.' }
    Set-Location -LiteralPath $snapshot
    $composeArgs=@('compose','--env-file',$envFile,'-f','compose.yml','-f','compose.cloud.yml','--profile','cloud')
    if ($cli -and (Test-Path -LiteralPath $envFile)) {
        $generator=[Security.Cryptography.RandomNumberGenerator]::Create()
        try {
            foreach ($key in @('CONFIG_SERVER_PASSWORD','EUREKA_PASSWORD')) {
                $inherited=[Environment]::GetEnvironmentVariable($key,'Process')
                if (!$inherited -and !(Select-String -LiteralPath $envFile -Pattern "^\s*$key\s*=\s*[^#\s]" -Quiet)) {
                    $bytes=New-Object byte[] 32
                    $generator.GetBytes($bytes)
                    [Environment]::SetEnvironmentVariable($key,([BitConverter]::ToString($bytes).Replace('-','')),'Process')
                    $details.Add("$key - identifiant secret genere pour cette execution, hors .env.")
                }
            }
        } finally { $generator.Dispose() }
        Check 'Compose Access' { $null=Native docker.exe @('compose','--env-file',$envFile,'-f','compose.yml','--profile','access','config','--quiet') 'compose-access' }
        Check 'Compose Cloud' { $null=Compose @('config','--quiet') 'compose-cloud' }
    } else { Record 'Compose Access' BLOCKED 'CLI ou .env absent.'; Record 'Compose Cloud' BLOCKED 'CLI ou .env absent.' }

    if ($results.Maven -eq 'PASS') {
        Check 'Tests Cloud' {
            $failed=$false
            try { $null=Maven @('--fail-at-end','-pl','services/config-server,services/discovery-server,services/api-gateway','-am','clean','verify') 'maven-cloud' } catch { $failed=$true }
            foreach ($module in $modules) {
                try { Save-Tests $module $expected[$module] $false } catch { $failed=$true }
                try { Save-Coverage $module } catch { $failed=$true }
            }
            if ($failed) { throw 'Validation:tests ou preuves Cloud incomplets.' }
        }
        if ($docker) {
            Check 'Tests Access' {
                # Testcontainers controls its own database. Live Cloud connections are validated below.
                $env:SPRING_CLOUD_CONFIG_ENABLED='false'
                $env:EUREKA_CLIENT_ENABLED='false'
                $failed=$false
                try { $null=Maven @('-P','spring-cloud','-pl','services/access-service','-am','clean','verify') 'maven-access' } catch { $failed=$true }
                finally { $env:SPRING_CLOUD_CONFIG_ENABLED=$saved.SPRING_CLOUD_CONFIG_ENABLED; $env:EUREKA_CLIENT_ENABLED=$saved.EUREKA_CLIENT_ENABLED }
                Save-Tests 'access-service' 86 $true
                if ($failed) { throw 'Validation:Maven Access en echec.' }
            }
            Check 'Couverture Access' {
                Save-Coverage 'access-service'
                $csv=Import-Csv -LiteralPath 'services/access-service/target/site/jacoco/jacoco.csv'
                $limits=@{Global=80;Domaine=90;Application=85}
                foreach ($scope in @('Global','Domaine','Application')) {
                    $classes=switch ($scope) {
                        'Domaine' { $csv | Where-Object PACKAGE -like 'ma.ardalkhair.access.domain*' }
                        'Application' { $csv | Where-Object PACKAGE -like 'ma.ardalkhair.access.application*' }
                        default { $csv }
                    }
                    $ok=[int](($classes | Measure-Object LINE_COVERED -Sum).Sum)
                    $missed=[int](($classes | Measure-Object LINE_MISSED -Sum).Sum)
                    if (!$ok -and !$missed) { throw "Validation:couverture absente pour $scope." }
                    $rate=[math]::Round(100*$ok/($ok+$missed),2)
                    $details.Add("JaCoCo Access $scope $rate %, seuil $($limits[$scope]) %")
                    if ($rate -lt $limits[$scope]) { throw "Validation:seuil Access non atteint ($scope)." }
                }
            }
        } else { Record 'Tests Access' BLOCKED 'Testcontainers requiert Docker.'; Record 'Couverture Access' BLOCKED 'Execution complete indisponible.' }
    }
    if (!$docker) { Record 'Images' BLOCKED 'Docker inaccessible.' }
    elseif ($results['Compose Cloud'] -eq 'PASS') {
        Check 'Images' { $null=Compose (@('build')+$modules+'access-service') 'docker-build' }
    }
    if ($results.Images -eq 'PASS') {
        Check 'Demarrage' { $null=Compose @('up','-d','--wait','--wait-timeout','360') 'docker-up'; $null=Http '/actuator/health' 200 }
    }
    if ($results.Demarrage -eq 'PASS') {
        Check 'Config Server' {
            $probe=@'
set -eu
base=http://127.0.0.1:8888
status() {
  wget -S -O /dev/null "$@" 2>&1 | awk '/HTTP\/[0-9.]+ [0-9]+/{code=$2} END{print code}'
}
[ "$(status "$base/access-service/default")" = 401 ]
[ "$(status --user="$CONFIG_SERVER_USERNAME" --password="$CONFIG_SERVER_PASSWORD-invalid" "$base/access-service/default")" = 401 ]
[ "$(status --user="$CONFIG_SERVER_USERNAME" --password="$CONFIG_SERVER_PASSWORD" "$base/actuator/env")" = 403 ]
[ "$(status --user="$CONFIG_SERVER_USERNAME" --password="$CONFIG_SERVER_PASSWORD" "$base/internal-config/access-service/default")" = 403 ]
for profile in default dev test prod docker,cloud; do
  wget -qO- --user="$CONFIG_SERVER_USERNAME" --password="$CONFIG_SERVER_PASSWORD" "$base/access-service/$profile"
  printf '\n'
done
'@
            $r=Compose @('exec','-T','config-server','sh','-ec',$probe) 'config-http'
            $lines=@($r.Stdout -split '\r?\n' | Where-Object {$_})
            $profiles=@('default','dev','test','prod','docker,cloud')
            $allowed=@{'server.shutdown'='^(graceful|immediate)$';'spring.lifecycle.timeout-per-shutdown-phase'='^[1-9][0-9]?s$';'logging.level.ma.ardalkhair'='^(INFO|WARN|ERROR)$'}
            if ($lines.Count -ne $profiles.Count) { throw 'Validation:reponses Config incompletes.' }
            for ($i=0; $i -lt $profiles.Count; $i++) {
                $json=$lines[$i] | ConvertFrom-Json
                if ($json.name -ne 'access-service' -or ($json.profiles -join ',') -ne $profiles[$i] -or !$json.propertySources.Count) { throw 'Validation:profil Config inattendu.' }
                foreach ($source in $json.propertySources) {
                    foreach ($property in $source.source.PSObject.Properties) {
                        if (!$allowed.ContainsKey($property.Name) -or $property.Value -notmatch $allowed[$property.Name]) { throw 'Validation:Config publie une propriete ou valeur hors liste autorisee.' }
                    }
                }
            }
        }
        Check 'Eureka' {
            $probe=@'
set -eu
url=http://127.0.0.1:8761/eureka/apps/ACCESS-SERVICE
for i in $(seq 1 30); do
  if wget -qO- --user="$EUREKA_USERNAME" --password="$EUREKA_PASSWORD" "$url" | grep -q '<status>UP</status>'; then exit 0; fi
  sleep 2
done
exit 1
'@
            $null=Compose @('exec','-T','discovery-server','sh','-ec',$probe) 'eureka-http'
        }
        Check 'Gateway et CORS' {
            $null=Http '/actuator/health' 200
            $null=Http '/api/v1/accounts/register' 401 @{} POST '{}'
            $null=Http '/api/v1/accounts/me/status' 401 @{Authorization='Bearer invalid'}
            $null=Http '/actuator/env' 401
            $r=Compose @('exec','-T','api-gateway','printenv','GATEWAY_CORS_ALLOWED_ORIGINS')
            $origin=($r.Stdout.Trim() -split ',')[0].Trim()
            $headers=@{Origin=$origin;'Access-Control-Request-Method'='GET'}
            $response=Http '/api/v1/accounts/me' 200 $headers OPTIONS
            if ($response.Headers['Access-Control-Allow-Origin'] -ne $origin) { throw 'Validation:origine CORS autorisee absente.' }
            $headers.Origin='https://origin.invalid'
            $null=Http '/api/v1/accounts/me' 403 $headers OPTIONS
            if ($results['Tests Cloud'] -ne 'PASS') { throw 'Validation:preuves HTTP 429/502/503/504 indisponibles.' }
            $details.Add('429, 502, 503 et 504 verifies par les tests Gateway sans interrompre Access.')
        }
        if ((!$AccessToken -or !$ExpiredToken) -and !$NonInteractive) {
            $inputTokens=Read-Host 'JWT agriculteur actif puis JWT expire, separes par une espace (saisie masquee)' -AsSecureString
            try {
                $pair=(Plain $inputTokens).Trim() -split '\s+'
                if ($pair.Count -eq 2) { $AccessToken=ConvertTo-SecureString $pair[0] -AsPlainText -Force; $ExpiredToken=ConvertTo-SecureString $pair[1] -AsPlainText -Force }
            } finally { $pair=$null; $inputTokens.Dispose() }
        }
        if (!$AccessToken -or !$ExpiredToken) { Record 'JWT et permissions' BLOCKED 'Deux JWT Keycloak de validation requis.' }
        else {
            Check 'JWT et permissions' {
                $claims=Jwt-Claims (Plain $ExpiredToken)
                $now=[DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
                if ($claims.iss -ne 'http://localhost:9090/realms/ard-al-khair' -or
                    @($claims.aud) -notcontains 'ard-access-service' -or !$claims.exp -or [long]$claims.exp -gt ($now-60)) {
                    throw 'Validation:jeton expire du realm et de l audience Access attendu.'
                }
                $valid=@{Authorization='Bearer '+(Plain $AccessToken)}
                $expired=@{Authorization='Bearer '+(Plain $ExpiredToken)}
                Direct-Access (Plain $AccessToken) 200
                Direct-Access (Plain $ExpiredToken) 401
                Direct-Access 'invalid' 401
                $response=Http '/api/v1/accounts/me/status' 200 $valid
                if (($response.Content | ConvertFrom-Json).statut -ne 'ACTIF') { throw 'Validation:compte de validation inactif.' }
                $response=Http '/api/v1/accounts/me' 200 $valid
                if (($response.Content | ConvertFrom-Json).role -ne 'AGRICULTEUR') { throw 'Validation:compte agriculteur attendu.' }
                $null=Http '/api/v1/accounts?taille=1' 403 $valid
                $null=Http '/api/v1/validation-route-absente' 404 $valid
                $null=Http '/actuator/env' 403 $valid
                $null=Http '/api/v1/accounts/me/status' 401 $expired
            }
        }
    }
} catch { Record 'Orchestration' FAIL 'Execution interrompue.' }
finally {
    Pop-Location
    foreach ($key in $keys) { [Environment]::SetEnvironmentVariable($key,$saved[$key],'Process') }
    $success=@($results.Values | Where-Object {$_ -ne 'PASS'}).Count -eq 0
    $verdict=if ($success) { 'SPRING CLOUD INFRASTRUCTURE V1.0.0 '+[char]0x2014+' VALID'+[char]0x00C9+'E.' }
        elseif ($results.Values -contains 'FAIL') {'FAIL'} else {'BLOCKED'}
    $report=@('# Validation Spring Cloud','',(Get-Date -Format 'yyyy-MM-ddTHH:mm:ssK'),'',$verdict,'','| Controle | Statut |','|---|---|')
    $report+=@($results.Keys | ForEach-Object {"| $_ | $($results[$_]) |"})
    $report+=@('','## Preuves','')+@($details | ForEach-Object {"- $_"})
    Set-Content -LiteralPath (Join-Path $proof 'rapport.md') -Value $report -Encoding UTF8
    Write-Host "Rapport : $(Join-Path $proof 'rapport.md')"
    Write-Host $verdict
}
if ($success) { exit 0 }
if ($results.Values -contains 'FAIL') { exit 1 }
exit 2
