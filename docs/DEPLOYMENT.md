# Déployer SmartCampus

Pour essayer l’application avec les images publiques et Docker Compose, suivre le [README](../README.md#essayer-lapplication). Les étapes ci-dessous servent à reproduire la livraison Jenkins ou à retrouver une installation existante.

## Configurer Jenkins

1. Copier [`.env.example`](../.env.example) en `.env`, renseigner les mots de passe MySQL et le secret JWT, puis lancer `docker compose up -d --build jenkins`. Ouvrir [Jenkins](http://localhost:8080). Sur une installation neuve, récupérer le mot de passe initial avec `docker exec smartcompus-jenkins cat /var/jenkins_home/secrets/initialAdminPassword`.
2. Installer les plugins **Pipeline**, **Git**, **GitHub**, **NodeJS** et **Credentials Binding**. Dans **Manage Jenkins → Tools**, créer l’installation `NodeJS 22.16.0` et sélectionner cette version.
3. Créer un job **Pipeline script from SCM** avec le dépôt `git@github.com:0xshazam/SmartCompus.git`, un identifiant SSH autorisé, la clé d’hôte GitHub vérifiée, la branche `*/main` et le chemin `Jenkinsfile`. Un job manuel avec `AZURE_ACTION=NONE`, `PUBLISH_IMAGES` et `DEPLOY_APPLICATION` décochés suffit pour construire et tester.
4. Pour publier, ajouter un credential **Username with password** nommé `dockerhub-aymen`, avec un compte autorisé à écrire dans `dgexter/smartcampus` et son jeton. Pour un autre dépôt Docker Hub, mettre à jour `IMAGE_REPO` dans le [Jenkinsfile](../Jenkinsfile) et dans `.env.delivery`.

### Activer le déclenchement GitHub

Renseigner `NGROK_AUTHTOKEN` dans `.env` puis lancer `docker compose up -d ngrok`. Relever le domaine dans `docker compose logs ngrok`. Dans GitHub, ajouter `https://<domaine-ngrok>/github-webhook/` comme webhook push, avec le type `application/json` et la vérification SSL activée. Configurer le même secret de signature dans GitHub et dans les paramètres du plugin GitHub de Jenkins, via un credential **Secret text**. Activer **GitHub hook trigger for GITScm polling** sur le job CI.

La [règle ngrok](../infra/ngrok/webhook-only.yml) filtre les requêtes vers le webhook. Si le Jenkins de l’équipe était arrêté, utiliser **Redeliver** dans GitHub ou relancer le job. Réserver ce Jenkins aux jobs de confiance de l’équipe, car il utilise le socket Docker local.

## Livrer sur Azure

Il faut PowerShell 7, Azure CLI et un abonnement où votre compte peut créer les ressources, le principal de service et ses attributions de rôles. Le script utilise Spain Central et `Standard_B2s_v2` par défaut. Choisir un autre emplacement ou une autre taille avec `-Location` et `-VmSize` si nécessaire.

### Préparer une fois

Depuis la racine du dépôt, se connecter à Azure avec MFA et sélectionner l’abonnement voulu.

```powershell
az login
az account list -o table
az account set --subscription '<nom ou ID de votre abonnement>'
./infra/azure/bootstrap.ps1
```

Le [script](../infra/azure/bootstrap.ps1) crée `rg-smartcampus`, un backend d’état Terraform privé dans `rg-smartcampus-tfstate` et le principal de service Jenkins. Son rôle **Contributor** porte sur le groupe applicatif. Son rôle **Storage Blob Data Contributor** porte sur le conteneur d’état `tfstate`. Le script écrit `sp.json` et `settings.env` dans `.smartcampus-release/azure`.

Créer une clé SSH dédiée au compte `scdeploy`. À l’invite, laisser la phrase secrète vide pour permettre son usage par le job.

```powershell
ssh-keygen -t rsa -b 3072 -f .smartcampus-release/azure/scdeploy
```

Avec Ansible installé, créer le fichier chiffré avec `ansible-vault create .smartcampus-release/azure/vault.yml`. Le YAML contient `db_password`, `mysql_root_password`, `jwt_secret` (au moins 64 caractères ASCII) et `demo_password`. Choisir des secrets propres à la livraison et garder les mots de passe stables tant que le volume MySQL est utilisé.

| ID dans Jenkins | Type | Valeur |
| --- | --- | --- |
| `smartcampus-azure-sp` | Username with password | `client_id` et `client_secret` de `sp.json` |
| `smartcampus-azure-tenant` | Secret text | `tenant` de `sp.json` |
| `smartcampus-azure-subscription` | Secret text | `subscription` de `sp.json` |
| `smartcampus-azure-settings` | Secret file | `settings.env` |
| `smartcampus-azure-ssh` | SSH Username with private key | `scdeploy` et sa clé privée |
| `smartcampus-azure-vault` | Secret file | YAML chiffré |
| `smartcampus-azure-vault-password` | Secret text | Mot de passe du Vault |
| `smartcampus-azure-demo-password` | Secret text | Même valeur que `demo_password` |

Supprimer la copie de `sp.json` après avoir enregistré les credentials. Pour publier, le job Azure utilise aussi `dockerhub-aymen`.

### Déployer

Dans **smartcampus-azure → Build with Parameters**, laisser `DEPLOY_APPLICATION` décoché. Choisir `AZURE_ACTION` sur `main`.

| Action | Résultat |
|---|---|
| `DEPLOY` | Tests, images nécessaires, Terraform, démarrage de la VM, Ansible, puis réservation HTTPS. La VM reste active. |
| `START` | Redémarre la VM existante et attend les deux contrôles HTTPS. |
| `STATUS` | Affiche l’état de la VM dans la console Jenkins. |
| `PAUSE` | Désalloue la VM et attend l’état `deallocated`. |
| `PLAN_DESTROY` | Prévisualise les suppressions Terraform sans les appliquer. |
| `NONE` | CI sans intervention sur Azure. Sur `main`, `PUBLISH_IMAGES` permet aussi de mettre à jour les alias Docker Hub. |

Pour une démo de la version en place, choisir **START** puis **PAUSE** à la fin. Après une livraison interrompue, vérifier **STATUS** et utiliser **PAUSE** si nécessaire. Les actions de gestion de la VM ignorent les tests et la construction des images.

Jenkins lit séparément les empreintes Git de `backend/` et `frontend/`. Il vérifie la présence de chaque tag par une requête HEAD sur Docker Hub. Une modification du frontend seul conserve donc le backend, et une modification de ce guide conserve les deux images. Si un tag manque, Jenkins construit le composant concerné. Une erreur d’accès au registre arrête la livraison. La paire historique du build #8 garde ses tags d’origine. Les nouvelles versions utilisent `tree-<empreinte du dossier>`.

Azure utilise les deux digests exacts. Le champ `release` de `/api/health` identifie le backend. Pour reproduire la paire avec Compose, recopier les lignes `BACKEND_TAG` et `FRONTEND_TAG` de l’artefact `images.env` dans `.env.delivery`. Elles ont priorité sur `IMAGE_TAG`.

[Terraform](../infra/terraform/azure) configure la VM, son IP statique et l’accès SSH limité à l’adresse publique de Jenkins. [Ansible](../infra/ansible/azure.yml) installe K3s, vérifie les empreintes des images et attend les services. MySQL reste interne et utilise un volume persistant. Traefik obtient le certificat HTTPS via Let’s Encrypt.

Le build #8 a publié la paire `sha-d0820360c4f4` et vérifié le parcours `PENDING → ACTIVE → CANCELLED` sur l’URL publique. À chaque livraison validée, les artefacts du build donnent l’URL (`azure-url.txt`), le résultat (`azure-verification.json`) et les empreintes des images.

### Reprendre une session

Avec Azure CLI connecté au même abonnement, démarrer la VM existante et attendre que K3s relance les services. Ouvrir la même URL HTTPS. `/api/health` indique la version servie.

```powershell
az vm start -g rg-smartcampus -n vm-smartcampus
```

Après la session, désallouer la VM. Le disque, l’IP statique et l’état Terraform restent en place.

```powershell
az vm deallocate -g rg-smartcampus -n vm-smartcampus
```

### Suppression définitive

MySQL utilise le disque de la VM. Sauvegarder les données hors de la VM et tester la restauration avant toute suppression. Jenkins propose uniquement la prévisualisation. Pour une suppression volontaire, utiliser le même backend distant et les mêmes variables que [provision.sh](../infra/azure/provision.sh), puis exécuter `terraform -chdir=infra/terraform/azure destroy` et examiner le plan avant confirmation. Conserver le stockage de l’état dans le groupe séparé.

## Livrer sur Minikube

Démarrer un profil dédié et générer le kubeconfig que le conteneur Jenkins utilisera.

```powershell
minikube start -p smartcampus-release --driver=docker --kubernetes-version=v1.34.0 --cpus=2 --memory=3072 --keep-context
New-Item -ItemType Directory -Force .smartcampus-release | Out-Null
.\infra\minikube\export-kubeconfig.ps1 -Destination .smartcampus-release\kubeconfig
$env:SMARTCAMPUS_KUBE_CONFIG = (Resolve-Path .smartcampus-release\kubeconfig).Path
docker compose -f docker-compose.yml -f docker-compose.minikube.yml up -d --build jenkins
```

Dans Jenkins, créer `smartcampus-minikube-vault` (**Secret file**) avec les mêmes clés YAML que pour Azure, `smartcampus-minikube-vault-password` et `smartcampus-demo-password` (**Secret text**). Lancer le job avec `DEPLOY_APPLICATION` coché, `AZURE_ACTION=NONE` et `PUBLISH_IMAGES` décoché. Le test archive `minikube-verification.json`.

```powershell
kubectl --context smartcampus-release -n smartcampus get pods,pvc
kubectl --context smartcampus-release -n smartcampus port-forward service/smartcampus-frontend 3001:80
```

Ouvrir [localhost:3001](http://localhost:3001) avec le mot de passe défini dans Vault. Libérer le port 3001 si la livraison Compose tourne déjà. Arrêter le port-forward puis exécuter `minikube stop -p smartcampus-release` pour garder les données du cluster. Régénérer le kubeconfig si l’accès a changé.

<details>
<summary>TP Kubernetes initial avec kubectl</summary>

Sur un profil Minikube distinct, démarrer le cluster avec `minikube start --driver=docker --cpus=2 --memory=4096`. Copier [`k8s/secret.yaml.example`](../k8s/secret.yaml.example) en `k8s/secret.yaml` et renseigner les secrets.

```powershell
kubectl apply -f k8s/00-namespace.yaml
kubectl apply -f k8s/configmap.yaml -f k8s/secret.yaml -f k8s/mysql.yaml
kubectl rollout status statefulset/mysql -n smartcampus --timeout=180s
kubectl apply -f k8s/deployment.yaml -f k8s/service.yaml
kubectl rollout status deployment/smartcampus -n smartcampus --timeout=300s
kubectl port-forward service/smartcampus -n smartcampus 8084:80
```

Vérifier [la santé de l’API](http://localhost:8084/health). Dans un autre terminal, appliquer le tag suivant pour rejouer la mise à jour, puis revenir à la révision précédente.

```powershell
kubectl set image deployment/smartcampus smartcampus=docker.io/dgexter/smartcampus:backend-sha-e565095fe0cc -n smartcampus
kubectl rollout status deployment/smartcampus -n smartcampus --timeout=300s
kubectl rollout history deployment/smartcampus -n smartcampus
kubectl rollout undo deployment/smartcampus -n smartcampus
kubectl rollout status deployment/smartcampus -n smartcampus --timeout=300s
```

</details>
