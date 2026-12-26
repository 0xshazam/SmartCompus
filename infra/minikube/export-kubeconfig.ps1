param(
    [Parameter(Mandatory)]
    [string]$Destination
)

$ErrorActionPreference = 'Stop'
$profileName = 'smartcampus-release'
$config = kubectl --context $profileName config view --minify --flatten --raw -o json | ConvertFrom-Json
if ($LASTEXITCODE -ne 0 -or $config.'current-context' -ne $profileName) {
    throw "Le profil Minikube $profileName doit être démarré."
}
# Le certificat de Minikube inclut déjà le nom DNS du nœud Docker.
$config.clusters[0].cluster.server = "https://${profileName}:8443"
$config | ConvertTo-Json -Depth 10 | Set-Content -LiteralPath $Destination -Encoding utf8
