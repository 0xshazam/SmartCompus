# Run once from a signed-in Azure CLI session with permissions to assign roles.
param(
    [string]$Location = 'spaincentral',
    [string]$VmSize = 'Standard_B2s'
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $true
$account = az account show --output json | ConvertFrom-Json
$subscription = $account.id
$hash = [Security.Cryptography.SHA256]::HashData([Text.Encoding]::UTF8.GetBytes($subscription))
$suffix = [Convert]::ToHexString($hash).Substring(0, 8).ToLowerInvariant()
$group = 'rg-smartcampus'
$stateGroup = 'rg-smartcampus-tfstate'
$storage = "stsc${suffix}state"
$scope = "/subscriptions/$subscription/resourceGroups/$group"
$stateScope = "/subscriptions/$subscription/resourceGroups/$stateGroup"
$containerScope = "$stateScope/providers/Microsoft.Storage/storageAccounts/$storage/blobServices/default/containers/tfstate"
$local = Join-Path $PSScriptRoot '../../.smartcampus-release/azure'
New-Item -ItemType Directory -Path $local -Force | Out-Null
$local = (Resolve-Path -LiteralPath $local).Path

az group create --name $group --location $Location --tags project=smartcampus purpose=soutenance --output none
az group create --name $stateGroup --location $Location --tags project=smartcampus purpose=terraform-state --output none
az storage account create --name $storage --resource-group $stateGroup --location $Location --sku Standard_LRS --allow-blob-public-access false --min-tls-version TLS1_2 --output none

# Use the current Azure principal's control-plane authorization to create the container.
az rest --method put --uri "https://management.azure.com${containerScope}?api-version=2025-01-01" --body '{"properties":{"publicAccess":"None"}}' --output none

$identityFile = Join-Path $local 'sp.json'
if (!(Test-Path -LiteralPath $identityFile)) {
    # Store the credential directly in an ignored local file.
    $principal = az ad sp create-for-rbac --name "smartcampus-jenkins-$suffix" --skip-assignment --output json | ConvertFrom-Json
    if (!$principal.appId -or !$principal.password) { throw 'Azure did not return a service principal credential.' }
    @{
        client_id = $principal.appId
        client_secret = $principal.password
        tenant = $principal.tenant
        subscription = $subscription
    } | ConvertTo-Json | Set-Content -LiteralPath $identityFile -Encoding utf8
}
$identity = Get-Content -LiteralPath $identityFile -Raw | ConvertFrom-Json
if ($identity.subscription -ne $subscription) { throw 'The saved identity belongs to another subscription.' }
$objectId = az ad sp show --id $identity.client_id --query id --output tsv
az role assignment create --assignee-object-id $objectId --assignee-principal-type ServicePrincipal --role Contributor --scope $scope --output none
az role assignment create --assignee-object-id $objectId --assignee-principal-type ServicePrincipal --role 'Storage Blob Data Contributor' --scope $containerScope --output none

# Register providers while using the owner's session. Jenkins permissions stay within the resource group.
foreach ($name in 'Microsoft.Compute','Microsoft.Network','Microsoft.Storage') {
    if ((az provider show --namespace $name --query registrationState --output tsv) -ne 'Registered') {
        az provider register --namespace $name --wait --output none
    }
}

@(
    "AZURE_STATE_RESOURCE_GROUP=$stateGroup"
    "AZURE_STATE_STORAGE=$storage"
    "TF_VAR_rg_name=$group"
    "TF_VAR_dns_label=smartcampus-$suffix"
    "TF_VAR_location=$Location"
    "TF_VAR_vm_size=$VmSize"
    "K3S_VERSION=v1.34.3+k3s1"
) | Set-Content -LiteralPath (Join-Path $local 'settings.env') -Encoding utf8NoBOM

Write-Output 'SmartCampus application group, separate state group and Jenkins service principal are ready.'
