# SmartCompus

Projet du module **Écosystème DevOps** à l’ENSA Khouribga. Les étudiants et les professeurs recherchent une salle libre et envoient une demande de réservation. L’administration approuve ou refuse les demandes. Chacun peut consulter son historique et annuler ses réservations à venir.

**Équipe** · Yasser Moudrik, Aymen Hajry et Amine Moufakkir · [Suivi Jira](https://aymanehajry4.atlassian.net/jira/software/projects/SC/boards/3/backlog)

## Lancer l’application livrée

C’est le démarrage le plus rapide pour tester l’application complète. Docker Desktop avec Compose v2 suffit. Exécuter les commandes depuis la racine du dépôt, avec PowerShell.

Pour la première exécution, copier le modèle de configuration.

```powershell
if (-not (Test-Path .env.delivery)) { Copy-Item .env.delivery.example .env.delivery }
```

Dans `.env.delivery`, renseigner `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD` et `JWT_SECRET`. Utiliser un secret JWT aléatoire d’au moins 64 caractères ASCII. Les valeurs déjà utilisées par une base locale doivent être conservées.

```powershell
docker compose --env-file .env.delivery -f docker-compose.delivery.yml up -d
```

Ouvrir [localhost:3001](http://localhost:3001) avec le nom `localhost` attendu par la configuration CORS. Le profil de démonstration crée ces comptes sur une base neuve.

| Rôle | Adresse | Mot de passe initial |
| --- | --- | --- |
| Étudiant | `etudiant@smartcompus.com` | `1234` |
| Professeur | `professeur@smartcompus.com` | `1234` |
| Administrateur | `admin@smartcompus.com` | `1234` |

### Tester une demande de réservation

Utiliser deux onglets ouverts séparément sur la même application. Chaque onglet conserve sa session. Pour tester une modification avant sa publication sur Docker Hub, utiliser le [mode développement](#développer-depuis-le-code).

1. **Étudiant ou professeur** — Dans **Salles**, choisir un créneau futur en heure de Casablanca. Le nom et la capacité peuvent affiner la recherche. Cliquer sur **Réserver**, puis **Envoyer la demande**. La demande en attente bloque le créneau.
2. **Administrateur** — Ouvrir **Demandes**, puis **Actualiser** si nécessaire. Approuver ou refuser la demande. Les réservations personnelles de l’administrateur sont confirmées directement.
3. **Demandeur** — Dans **Réservations**, cliquer sur **Actualiser**. Une réservation confirmée ou en attente peut être annulée avant son début. Un refus ou une annulation libère la salle. Sans décision au début du créneau, la demande expire.

Les images viennent du dépôt public [dgexter/smartcampus](https://hub.docker.com/r/dgexter/smartcampus). `IMAGE_TAG=main` sélectionne `backend-main` et `frontend-main`. Pour utiliser la paire d’images du build qui a fourni le backend Kubernetes v2, définir `IMAGE_TAG=sha-e565095fe0cc`. Après un changement de tag ou pour récupérer les images les plus récentes, ajouter `--pull always` à la commande de démarrage.

La commande suivante arrête la livraison et conserve sa base de données.

```powershell
docker compose --env-file .env.delivery -f docker-compose.delivery.yml down
```

## Architecture et modes d’exécution

```text
Livraison   Navigateur :3001 → Nginx / React → /api → Spring Boot → MySQL
CI          Push sur main → webhook GitHub → ngrok → Jenkins → Docker Hub
Kubernetes  Port-forward → Service ClusterIP → 3 pods Spring Boot → MySQL + PVC
Azure       Jenkins → Docker Hub → K3s sur une VM Azure → HTTPS
```

| Mode | Usage | Accès |
| --- | --- | --- |
| Livraison Docker Compose | Lancer le frontend, l’API et la base à partir des images publiées | [Application 3001](http://localhost:3001) |
| Développement | Modifier le code et exécuter Spring Boot et Vite localement | [Vite 3000](http://localhost:3000) · [API 8081](http://localhost:8081/health) · MySQL 3307 |
| Jenkins local | Démontrer la CI et recevoir les notifications GitHub | [Jenkins 8080](http://localhost:8080) |
| Minikube | Démontrer le déploiement du backend et de MySQL, les sondes, la mise à l’échelle et le rollback | [Santé de l’API 8080](http://localhost:8080/health) après le port-forward |

En livraison, Nginx sert les fichiers React et relaie `/api/` vers le service `api:8080`. L’API et MySQL communiquent sur le réseau Compose. Les modes développement et livraison ont chacun leur base et leur volume. Garder `-v` hors des commandes `down` pour conserver ces volumes. Les fichiers `.env`, `.env.delivery`, `frontend/.env.local` et les secrets Kubernetes restent locaux.

## Développer depuis le code

Prérequis sur la machine · Docker Desktop, JDK 17 ou compatible et Node.js 22. Le projet fournit le wrapper Maven.

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
if (-not (Test-Path frontend/.env.local)) { Copy-Item frontend/.env.example frontend/.env.local }
```

Renseigner les deux mots de passe MySQL et `JWT_SECRET` dans `.env`. Laisser `frontend/.env.local` pointer sur `http://localhost:8081` avec les ports par défaut. Démarrer MySQL et attendre l’état `healthy`.

```powershell
docker compose up -d mysql
docker compose ps mysql
```

Ouvrir deux terminaux depuis la racine du dépôt.

```powershell
# Terminal 1
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

```powershell
# Terminal 2
cd frontend
npm ci
npm run dev
```

Ouvrir [localhost:3000](http://localhost:3000). Le profil `dev` initialise les comptes et les salles de démonstration avec les mêmes valeurs par défaut que la livraison. `DEV_SEED_PASSWORD` s’applique aux comptes créés lors de l’initialisation. Pour arrêter cette pile, quitter Spring Boot et Vite puis lancer `docker compose down` à la racine.

## Jenkins et publication des images

Avec `NGROK_AUTHTOKEN` renseigné dans `.env`, `docker compose up -d` lance MySQL, Jenkins et ngrok. Le webhook GitHub vise `https://<domaine-ngrok>/github-webhook/`. Le job teste `main` après un push. Activer `DEPLOY_APPLICATION` pour une livraison complète.

Le [Jenkinsfile](Jenkinsfile) récupère le code, lance les tests Maven avec H2, produit le JAR et le dossier `dist/`, archive les artefacts et les utilise pour construire les images Docker. Les résultats JUnit sont archivés. La publication sur Docker Hub s’exécute sur `main` lorsque `PUBLISH_IMAGES` est activé.

<details>
<summary>Configurer Jenkins sur une nouvelle machine</summary>

1. Installer les plugins Pipeline, Git, GitHub et NodeJS. Dans **Manage Jenkins → Tools**, déclarer `NodeJS 22.16.0`.
2. Créer un job **Pipeline script from SCM** avec le dépôt `git@github.com:0xshazam/SmartCompus.git`, un identifiant SSH, la branche `*/main` et le fichier `Jenkinsfile`.
3. Activer **GitHub hook trigger for GITScm polling**. Dans les paramètres du plugin GitHub, sélectionner un credential **Secret text** qui correspond au secret de signature défini côté GitHub. Créer le webhook de l’équipe avec le type `application/json`, les événements push et la vérification SSL activée.
4. Pour publier, ajouter dans Jenkins le credential **Username with password** nommé `dockerhub-aymen`, avec un compte autorisé à écrire dans `dgexter/smartcampus` et son token. Pour tester un build local sans cette autorisation, lancer le job manuellement avec `PUBLISH_IMAGES` désactivé.

Le tunnel filtre les requêtes vers `POST /github-webhook/`. Le tableau de bord est accessible localement. Le webhook pointe vers un seul Jenkins de l’équipe. Si ce Jenkins ou ngrok était arrêté lors d’un push, utiliser **Redeliver** dans GitHub ou relancer le job manuellement. Le [conteneur Jenkins](infra/jenkins/Dockerfile) accède au moteur Docker local via le socket monté. Réserver ce Jenkins aux jobs de confiance de l’équipe.

</details>

## Livraison Azure sur K3s

Le job de livraison Azure utilise le `Jenkinsfile` de `main`. Avec `DEPLOY_AZURE` activé, il lance les tests, publie les deux images `sha-…` directement sur Docker Hub, applique Terraform et exécute Ansible. K3s récupère les images sur la VM. Après le déploiement, Jenkins archive `azure-url.txt` et le résultat de la réservation dans `azure-verification.json`.

Le dossier [infra/terraform/azure](infra/terraform/azure) contient la VM et le réseau. Créer une fois deux groupes. `rg-smartcampus-tfstate` contient le compte Storage et le conteneur privé `tfstate`. `rg-smartcampus` accueille la VM et le réseau. Donner au principal de service le rôle Contributor sur le groupe applicatif et Storage Blob Data Contributor sur le seul conteneur d’état. Préparer les fournisseurs Azure Compute, Network et Storage dans l’abonnement. Terraform conserve son état dans Azure Blob Storage.


Sur PowerShell 7, `./infra/azure/bootstrap.ps1` prépare le groupe, le stockage et le principal dans l’abonnement actif. Les deux fichiers générés dans `.smartcampus-release/azure` restent locaux. Utiliser `sp.json` pour les credentials d’identité Jenkins, puis supprimer cette copie du secret.

Configurer les credentials suivants dans Jenkins.

| Identifiant | Type | Contenu |
| --- | --- | --- |
| `dockerhub-aymen` | Username with password | Compte Docker Hub autorisé à publier |
| `smartcampus-azure-sp` | Username with password | Client ID et secret du principal de service |
| `smartcampus-azure-tenant` | Secret text | ID du tenant |
| `smartcampus-azure-subscription` | Secret text | ID de l’abonnement |
| `smartcampus-azure-settings` | Secret file | Variables shell `AZURE_STATE_RESOURCE_GROUP`, `AZURE_STATE_STORAGE`, `TF_VAR_rg_name`, `TF_VAR_dns_label`, `TF_VAR_location`, `TF_VAR_vm_size` et `K3S_VERSION` |
| `smartcampus-azure-ssh` | SSH Username with private key | Clé du compte `scdeploy`, distincte des accès Git |
| `smartcampus-azure-vault` | Secret file | YAML Vault avec `db_password`, `mysql_root_password`, `jwt_secret` et `demo_password` |
| `smartcampus-azure-vault-password` | Secret text | Mot de passe du fichier Vault |
| `smartcampus-azure-demo-password` | Secret text | Même valeur que `demo_password`, utilisée par le test |

L’adresse Azure est le seul point d’accès public à l’application. Traefik demande un certificat Let’s Encrypt. Nginx sert React et relaie `/api/` vers Spring Boot. MySQL utilise un PVC K3s et son port reste interne. Terraform autorise SSH depuis l’adresse publique de Jenkins. Ansible vérifie la clé d’hôte via Azure avant d’utiliser SSH. Garder les secrets de base stables entre deux livraisons.

## Livraison intégrée sur Minikube

Pour la démonstration, le job Jenkins teste le code, construit les deux images du commit et les charge dans Minikube avant de déployer SmartCampus dans le profil `smartcampus-release`. Terraform crée le namespace et le PVC utilisé par MySQL. Ansible charge les secrets Vault, applique les manifestes Kubernetes et attend les déploiements. Jenkins vérifie ensuite une réservation de bout en bout via le frontend.

### Préparer une fois

Depuis la racine du dépôt avec Docker Desktop démarré, créer un profil Minikube dédié et générer le kubeconfig utilisé par le conteneur Jenkins.

```powershell
minikube start -p smartcampus-release --driver=docker --kubernetes-version=v1.34.0 --cpus=2 --memory=3072 --keep-context
New-Item -ItemType Directory -Force .smartcampus-release | Out-Null
.\infra\minikube\export-kubeconfig.ps1 -Destination .smartcampus-release\kubeconfig
$env:SMARTCAMPUS_KUBE_CONFIG = (Resolve-Path .smartcampus-release\kubeconfig).Path
docker compose -f docker-compose.yml -f docker-compose.minikube.yml up -d --build jenkins
```

Dans Jenkins, ajouter les credentials suivants au job utilisant le `Jenkinsfile`.

| Identifiant | Type | Contenu |
| --- | --- | --- |
| `dockerhub-aymen` | Username with password | Compte autorisé dans `dgexter/smartcampus` et son token |
| `smartcampus-minikube-vault` | Secret file | YAML chiffré par Ansible Vault, avec `db_password`, `mysql_root_password`, `jwt_secret` (64 caractères ASCII minimum) et `demo_password` |
| `smartcampus-minikube-vault-password` | Secret text | Mot de passe de ce fichier Vault |
| `smartcampus-demo-password` | Secret text | Même valeur que `demo_password` pour le test de réservation |

Les mots de passe de la base et des comptes de démonstration sont conservés sur le volume. Garder leurs valeurs pour les livraisons suivantes. Le volume `jenkins_home` conserve l’état Terraform. Après un redémarrage du cluster, régénérer le kubeconfig si l’accès a changé.

### Lancer et vérifier

Lancer **Build with Parameters** avec `DEPLOY_APPLICATION` coché. Laisser `PUBLISH_IMAGES` décoché pour la démonstration sur Minikube. Le job charge les deux images de ce build dans le cluster. Cocher `PUBLISH_IMAGES` si la livraison doit aussi être publiée sur Docker Hub. Le build archive `minikube-verification.json` après avoir créé, approuvé et annulé une réservation de test.

```powershell
kubectl --context smartcampus-release -n smartcampus get pods,pvc
kubectl --context smartcampus-release -n smartcampus port-forward service/smartcampus-frontend 3001:80
```

Ouvrir [localhost:3001](http://localhost:3001). Libérer le port 3001 si la livraison Compose est déjà lancée. Les adresses de démonstration sont les mêmes que pour Compose et le mot de passe est celui défini dans Vault. `/api/health` affiche le tag de la version en cours. Pour ranger la démonstration, arrêter le port-forward puis utiliser `minikube stop -p smartcampus-release`, ce qui conserve ses données.

## Kubernetes · TP initial (backend et MySQL)

Ce mode déploie trois répliques de Spring Boot et un StatefulSet MySQL avec un volume persistant. Le Service ClusterIP cible les pods prêts. Le frontend se teste en mode livraison ou développement et le jeu de démonstration est désactivé dans le cluster.

<details>
<summary>Démarrer Minikube et vérifier le déploiement</summary>

Préparer `k8s/secret.yaml` à partir de [son modèle](k8s/secret.yaml.example) et remplacer les valeurs d’exemple. Puis lancer depuis la racine.

```powershell
minikube start --driver=docker --cpus=2 --memory=4096
kubectl apply -f k8s/00-namespace.yaml
kubectl apply -f k8s/configmap.yaml -f k8s/secret.yaml -f k8s/mysql.yaml
kubectl rollout status statefulset/mysql -n smartcampus --timeout=180s
kubectl apply -f k8s/deployment.yaml -f k8s/service.yaml
kubectl rollout status deployment/smartcampus -n smartcampus --timeout=300s
kubectl get deployment,statefulset,pods,services,pvc -n smartcampus
kubectl port-forward service/smartcampus -n smartcampus 8080:80
```

Dans un autre terminal, vérifier `curl.exe -i http://localhost:8080/health`. Si Jenkins occupe 8080, utiliser `8084:80` pour le port-forward et tester sur 8084.

Le [manifeste](k8s/deployment.yaml) fixe la version de départ sur `backend-sha-9ecceb067ad4`. Appliquer la version suivante pour rejouer la mise à jour.

```powershell
kubectl set image deployment/smartcampus smartcampus=docker.io/dgexter/smartcampus:backend-sha-e565095fe0cc -n smartcampus
kubectl rollout status deployment/smartcampus -n smartcampus --timeout=300s
kubectl rollout history deployment/smartcampus -n smartcampus
```

Relancer le port-forward s’il s’est arrêté pendant le remplacement du pod. Vérifier que `/health` retourne `release: v2`, puis revenir à la version précédente.

```powershell
kubectl rollout undo deployment/smartcampus -n smartcampus
kubectl rollout status deployment/smartcampus -n smartcampus --timeout=300s
```

`minikube stop` arrête le cluster en conservant ses données. Le déploiement Kubernetes se fait avec `kubectl`. Le job de livraison intégrée utilise un profil Minikube séparé.

</details>

## Tester et contribuer

Depuis `backend/`, exécuter `.\mvnw.cmd -B clean verify` sous PowerShell ou `sh ./mvnw -B clean verify` sous Linux/macOS. Depuis `frontend/`, exécuter `npm ci`, `npm test` puis `npm run build`.

Partir de `main` à jour, créer une branche `feature/SC-xx-description` et ouvrir une PR avec la clé Jira. Après la fusion, vérifier le résultat Jenkins et mettre le ticket à jour.

[Contrat API](docs/API-CONTRACT.md) · [Vérifications](docs/VALIDATION.md) · [Validation sur une seconde machine](docs/SC-33-SECOND-MACHINE-VALIDATION.md) · [Origine du projet](docs/SOURCE.md)
