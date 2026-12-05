[CmdletBinding()]
param(
    [switch]$IncludeManageUsers
)

$ErrorActionPreference = 'Stop'
$envFile = Join-Path $PSScriptRoot '..\..\..\.env'
$values = @{}
Get-Content -LiteralPath $envFile | ForEach-Object {
    if ($_ -match '^([^#=][^=]*)=(.*)$') { $values[$matches[1].Trim()] = $matches[2].Trim() }
}

$base = 'http://localhost:9090'
$realm = 'ard-al-khair'
$adminToken = (Invoke-RestMethod -Method Post -Uri "$base/realms/master/protocol/openid-connect/token" `
    -ContentType 'application/x-www-form-urlencoded' `
    -Body @{ grant_type = 'password'; client_id = 'admin-cli'; username = $values.KEYCLOAK_ADMIN_USER; password = $values.KEYCLOAK_ADMIN_PASSWORD }).access_token
$headers = @{ Authorization = "Bearer $adminToken" }

function Get-One([string]$uri) { @((Invoke-RestMethod -Headers $headers -Uri $uri))[0] }
function Add-ClientRole([string]$clientUuid, [string]$userUuid, $role) {
    $payload = '[' + ([pscustomobject]@{
        id = $role.id; name = $role.name; description = $role.description
        composite = $role.composite; clientRole = $role.clientRole; containerId = $role.containerId
    } | ConvertTo-Json -Compress) + ']'
    Invoke-RestMethod -Method Post -Headers $headers -ContentType 'application/json' `
        -Uri "$base/admin/realms/$realm/users/$userUuid/role-mappings/clients/$clientUuid" -Body $payload
}
function Add-ClientScopeRole([string]$clientUuid, [string]$managementUuid, $role) {
    $payload = '[' + ([pscustomobject]@{
        id = $role.id; name = $role.name; description = $role.description
        composite = $role.composite; clientRole = $role.clientRole; containerId = $role.containerId
    } | ConvertTo-Json -Compress) + ']'
    Invoke-RestMethod -Method Post -Headers $headers -ContentType 'application/json' `
        -Uri "$base/admin/realms/$realm/clients/$clientUuid/scope-mappings/clients/$managementUuid" -Body $payload
}

$accessClient = Get-One "$base/admin/realms/$realm/clients?clientId=ard-access-service"
$serviceAccount = Invoke-RestMethod -Headers $headers -Uri "$base/admin/realms/$realm/clients/$($accessClient.id)/service-account-user"
$managementClient = Get-One "$base/admin/realms/$realm/clients?clientId=realm-management"
$requiredRoles = @('query-users', 'view-users', 'view-realm')
if ($IncludeManageUsers) { $requiredRoles += 'manage-users' }
foreach ($name in $requiredRoles) {
    $role = Get-One "$base/admin/realms/$realm/clients/$($managementClient.id)/roles?search=$name"
    Add-ClientRole $managementClient.id $serviceAccount.id $role
    Add-ClientScopeRole $accessClient.id $managementClient.id $role
}

$kcAdminApi = Get-One "$base/admin/realms/$realm/client-scopes/730aa67f-8386-4760-855a-74012724fe3f"
try {
    Invoke-RestMethod -Method Put -Headers $headers -Uri "$base/admin/realms/$realm/clients/$($accessClient.id)/default-client-scopes/$($kcAdminApi.id)"
} catch {
    if ($_.Exception.Response.StatusCode.value__ -ne 409) { throw }
}

$realmConfig = Invoke-RestMethod -Headers $headers -Uri "$base/admin/realms/$realm"
$realmConfig.registrationAllowed = $true
$realmConfig.verifyEmail = $true
$realmConfig.resetPasswordAllowed = $true
$realmConfig.duplicateEmailsAllowed = $false
$realmConfig.smtpServer = [ordered]@{ host = 'mailpit'; port = '1025'; from = 'noreply@ard.example.test'; ssl = 'false'; starttls = 'false'; auth = 'false' }
Invoke-RestMethod -Method Put -Headers $headers -ContentType 'application/json' -Uri "$base/admin/realms/$realm" -Body ($realmConfig | ConvertTo-Json -Depth 20)

Write-Host ('KEYCLOAK_CONFIGURATION : PASS roles=' + ($requiredRoles -join ',') + ' scope=kc-admin-api')
