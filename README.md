# SmartCompus — Écosystème DevOps

Étude de cas du module **Écosystème DevOps — ENSA Khouribga** : une application de campus construite progressivement et suivie dans Jira, de Git/GitHub à Jenkins et Docker.

Fonctionnalités présentes : connexion/déconnexion, catalogue des salles avec recherche et disponibilité par créneau, création de réservations, consultation et annulation de ses réservations, tableau de bord avec compteurs adaptés au rôle.

Équipe : **Yasser Moudrik, Aymen Hajry et Amine Moufakkir**.
Les tâches et leur avancement sont suivis dans [Jira](https://aymanehajry4.atlassian.net/jira/software/projects/SC/boards/3/backlog).

## Choisir un mode d'exécution

| Objectif | Ce qui est exécuté | Accès principal |
| --- | --- | --- |
| Développer depuis les sources | MySQL dans Docker, Spring Boot et Vite sur la machine | Frontend : `http://localhost:3000`, API : `http://localhost:8081` |
| Tester les images du registre | MySQL, backend et frontend entièrement dans Docker Compose | Application : `http://localhost:3001` |
| Refaire le TP Kubernetes | MySQL et trois répliques du backend dans Minikube, sans frontend | API via port-forward : `http://localhost:8080` |

Les trois modes utilisent des données distinctes. `docker-compose.yml` fournit l'infrastructure de développement, `docker-compose.delivery.yml` exécute les images déjà publiées, et `k8s/` contient les manifestes du déploiement Kubernetes backend-only.

```text
backend/                    API Spring Boot, tests, Maven et Dockerfile du JAR
frontend/                   Interface React/Vite et Dockerfile Nginx de dist/
infra/jenkins/              Image Jenkins avec Docker CLI et Buildx
infra/ngrok/                Accès public limité au webhook GitHub
Jenkinsfile                 Tests, artefacts, construction et publication des images
docker-compose.yml          MySQL + Jenkins + ngrok pour développer et recevoir les webhooks
docker-compose.delivery.yml Frontend + API + MySQL pour tester la livraison
docs/                       Contrat API et notes techniques
```

## 1. Exécuter le projet localement depuis les sources

### Prérequis et configuration

Prérequis : Docker avec Compose v2, **JDK 17 ou compatible** (cible Java 17), **Node.js 22** et npm. Maven est fourni par le wrapper. Dans IntelliJ, ouvrir la racine et importer `backend/pom.xml` comme projet Maven.

Cloner le dépôt, puis créer les fichiers de configuration locaux.

Linux/macOS :

```bash
git clone git@github.com:0xshazam/SmartCompus.git
cd SmartCompus
cp .env.example .env
cp frontend/.env.example frontend/.env.local
```

Windows PowerShell :

```powershell
git clone git@github.com:0xshazam/SmartCompus.git
cd SmartCompus
Copy-Item .env.example .env
Copy-Item frontend/.env.example frontend/.env.local
```

Si le dépôt est déjà cloné, partir de sa racine et ne pas écraser les fichiers `.env` existants.

Dans `.env`, remplacer les valeurs `replace-with-...` de `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD` et `JWT_SECRET`. Utiliser des secrets différents ; le secret JWT doit contenir au moins 64 caractères ASCII.

Génération d'un secret sous Linux/macOS :

```bash
openssl rand -base64 48
```

Génération sous PowerShell :

```powershell
$secretBytes = New-Object byte[] 48
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($secretBytes)
[Convert]::ToBase64String($secretBytes)
$rng.Dispose()
```

`NGROK_AUTHTOKEN` n'est nécessaire que pour démarrer ngrok et Jenkins avec la pile DevOps complète. Pour le développement applicatif simple, conserver la valeur factice et démarrer uniquement MySQL.

Conserver la syntaxe `CLE=valeur`, sans espaces autour de `=` ni guillemets. `.env` et `frontend/.env.local` restent locaux et sont ignorés par Git.

### 1.1 Démarrer MySQL

Depuis la racine du dépôt :

```bash
docker compose up -d mysql
docker compose ps mysql
```

Attendre que MySQL soit `healthy`. Il est accessible sur `localhost:3307`, tandis que le backend local utilise les variables de `.env`.

### 1.2 Démarrer le backend

Linux/macOS :

```bash
cd backend
sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Windows PowerShell :

```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Il est aussi possible de lancer `ma.smartcampus.SmartCampusApplication` dans IntelliJ avec le profil `dev` et le dossier de travail `backend/`.

Vérifier le backend dans un autre terminal :

```bash
curl -i http://localhost:8081/health
```

### 1.3 Démarrer le frontend

Dans un troisième terminal, depuis la racine :

```bash
cd frontend
npm ci
npm run dev
```

Ouvrir **http://localhost:3000**. `frontend/.env.local` configure l'API sur `http://localhost:8081`.

| Service de développement | Adresse sur la machine |
| --- | --- |
| Frontend Vite | `http://localhost:3000` |
| Backend Spring Boot | `http://localhost:8081/api/...` |
| MySQL | `localhost:3307`, base/utilisateur `smartcampus`, mot de passe `DB_PASSWORD` |
| Endpoint de santé | `http://localhost:8081/health` |

### 1.4 Comptes de démonstration

Le profil `dev` initialise les tables, les rôles, les comptes et les salles de démonstration. Attendre `Development seed ready` avant de se connecter.

| Rôle | E-mail | Mot de passe initial |
| --- | --- | --- |
| Administrateur | `admin@smartcompus.com` | `1234` |
| Professeur | `professeur@smartcompus.com` | `1234` |
| Étudiant | `etudiant@smartcompus.com` | `1234` |

`DEV_SEED_PASSWORD` fixe le mot de passe initial (4 caractères minimum, 72 octets UTF-8 maximum). Les comptes existants sont conservés : changer cette variable ne réinitialise pas leur mot de passe. Les mots de passe sont hachés avec BCrypt. `DEV_SEED_ENABLED=false` désactive cette initialisation ; elle est limitée au profil `dev`.

Pour arrêter : utiliser `Ctrl+C` dans les terminaux Spring Boot et Vite, puis exécuter depuis la racine :

```bash
docker compose stop mysql
```

Le volume `mysql-data` conserve la base. `docker compose down` conserve également les volumes ; **ajouter `-v` efface les données**. Les variables MySQL n'initialisent qu'un volume vide : modifier les mots de passe dans `.env` ne change pas les identifiants d'une base déjà créée.

### 1.5 Démarrer aussi Jenkins et ngrok

Cette partie est facultative pour développer l'application. Remplacer d'abord `NGROK_AUTHTOKEN` dans `.env`, puis lancer :

```bash
docker compose up -d
docker compose ps
```

Jenkins est disponible sur `http://localhost:8080`. Le tunnel ngrok transmet uniquement les webhooks GitHub autorisés vers Jenkins.

## 2. Comprendre et configurer la CI Jenkins

Le `Jenkinsfile` décrit le flux suivant :

```text
Checkout → Test → Build → Archive artifacts → Build images → Publish images
```

- **Checkout** : récupérer le code et identifier son commit.
- **Test** : compiler et tester le backend avec Maven et H2, sans MySQL externe.
- **Build** : produire le JAR sans rejouer les tests, puis installer les dépendances frontend et générer `dist/`.
- **Archive artifacts** : conserver le JAR et `dist/` dans le build Jenkins.
- **Build images** : les Dockerfiles copient ces mêmes artefacts dans les images Java et Nginx, sans les recompiler.
- **Publish images** : sur `main`, si `PUBLISH_IMAGES` est activé, envoyer les images sur Docker Hub. Les branches de contribution construisent les images sans les publier.

Le dépôt Docker Hub **[dgexter/smartcampus](https://hub.docker.com/r/dgexter/smartcampus)** contient les images actuellement utilisées par les modes livraison et Kubernetes. Il contient deux familles de tags :

| Image | Dernière livraison | Livraison d’un commit précis |
| --- | --- | --- |
| Backend | `dgexter/smartcampus:backend-main` | `dgexter/smartcampus:backend-sha-<12 caractères>` |
| Frontend | `dgexter/smartcampus:frontend-main` | `dgexter/smartcampus:frontend-sha-<12 caractères>` |

### Configuration d’un Jenkins local

- Au premier démarrage, terminer l’assistant sur `http://localhost:8080` et installer les plugins Pipeline, Git et **NodeJS**.
- Dans **Manage Jenkins → Tools**, créer l’installation NodeJS nommée exactement `NodeJS 22.16.0`, version `22.16.0`. Le wrapper fournit Maven 3.9.9 ; Jenkins utilise le JDK 21 pour compiler la cible Java 17.
- Créer un job **Pipeline → Pipeline script from SCM**, Git, URL `git@github.com:0xshazam/SmartCompus.git`, branche `*/main`, Script Path `Jenkinsfile`. Ajouter le credential SSH donnant accès au dépôt GitHub privé.
- Pour publier, ajouter un credential **Username with password**, ID **`dockerhub-aymen`** : compte Docker Hub autorisé à écrire dans `dgexter/smartcampus` et token Docker Hub avec droit d’écriture. Le nom historique de l'ID est conservé car il est référencé par le `Jenkinsfile`. Le token reste dans Jenkins. Ce credential est distinct de la clé SSH GitHub.
- Le `Jenkinsfile` déclare `triggers { githubPush() }`. Activer **GitHub hook trigger for GITScm polling** dans le job pour le premier branchement ; un lancement **Build Now** initialise aussi les propriétés du Jenkinsfile. Après validation du webhook, décocher **Poll SCM** et retirer son ancien calendrier.

Jenkins archive aussi les résultats JUnit et, après publication réussie, `images.env`, `docker-compose.delivery.yml` et `.env.delivery.example`. Aucun test frontend n’est encore défini ; sa compilation est vérifiée. Ce job suit `main` : il vérifie le résultat après fusion et ne constitue pas une protection GitHub avant fusion.

`infra/jenkins/Dockerfile` ajoute Docker CLI et Buildx. Le socket Docker Desktop monté dans Jenkins permet aux jobs de contrôler ce moteur : utiliser uniquement le code de confiance du groupe. Jenkins garde son utilisateur non-root. Après une modification de cette image : `docker compose up -d --build jenkins`. Sur Linux, régler `DOCKER_GID` dans `.env` si le groupe du socket diffère de 0.

### Relier GitHub au Jenkins de l’équipe

ngrok fournit un point d’entrée HTTPS vers le Jenkins local. `infra/ngrok/webhook-only.yml` laisse passer uniquement `POST /github-webhook/` ; le tableau de bord et les autres routes Jenkins restent accessibles localement sur `http://localhost:8080`.

Configuration initiale par le responsable du Jenkins utilisé pour la CI :

1. Lancer `docker compose up -d`. Retrouver le domaine stable dans le tableau de bord ngrok ou dans `docker compose logs --tail=30 ngrok` ; la destination interne reste `jenkins:8080`.
2. Choisir un secret webhook aléatoire, le conserver dans `GITHUB_WEBHOOK_SECRET` du `.env` local et l’enregistrer dans Jenkins comme credential **Secret text**, ID `github-webhook-secret`. Dans **Manage Jenkins → System → GitHub → Advanced**, sélectionner ce credential dans la configuration du secret du hook. Ce secret signe les notifications ; il est distinct du token ngrok et des accès SSH/Docker Hub.
3. Dans le dépôt GitHub → **Settings → Webhooks → Add webhook**, saisir `https://<domaine-du-Jenkins-de-l’équipe>/github-webhook/`, contenu **application/json**, le même secret, **Just the push event**, vérification SSL activée et **Active**.
4. Dans le job Jenkins, conserver le dépôt SmartCompus et la branche `*/main`. Activer le déclencheur GitHub. Vérifier le `ping` dans les livraisons GitHub, puis faire une petite PR et la fusionner pour constater un build automatique du commit de `main`. Quand ce test réussit, désactiver l’ancien **Poll SCM**.

GitHub notifie les pushes du dépôt ; Jenkins vérifie si la branche configurée a changé. Un push sur une branche de travail seule ne doit pas lancer ce job sur `main` ; fusionner une PR ou pousser directement sur `main` le déclenche. La notification ne transporte pas les sources : le stage **Checkout** les récupère ensuite.

**Un seul Jenkins reçoit les événements du dépôt pour l’équipe.** Chacun peut lancer la même infrastructure avec son propre token/domaine ; cela ne modifie pas automatiquement le webhook partagé. Pour transférer la CI vers la machine d’un autre membre, configurer son Jenkins et mettre à jour l’URL et le secret du webhook GitHub avec lui.

Après cette configuration, le démarrage quotidien reste `docker compose up -d`. Arrêter Docker ou le tunnel rend le webhook indisponible : les événements manqués ne sont pas rejoués automatiquement ; utiliser **Redeliver** dans GitHub ou **Build Now** après redémarrage. Ne pas démarrer simultanément deux tunnels avec le même domaine de compte.

Références : [ngrok Docker](https://ngrok.com/download/docker), [domaines ngrok](https://ngrok.com/docs/gateway/domains), [plugin GitHub Jenkins](https://plugins.jenkins.io/github).

## 3. Exécuter les images publiées dans le registre

Ce mode ne compile rien localement. Il télécharge le frontend et le backend depuis Docker Hub, puis démarre ces deux images avec une base MySQL dédiée. Seuls Docker et Compose v2 sont nécessaires ; JDK, Maven et Node.js ne le sont pas.

Les images publiques peuvent être inspectées ou téléchargées directement :

```bash
docker pull docker.io/dgexter/smartcampus:backend-main
docker pull docker.io/dgexter/smartcampus:frontend-main
```

Pour exécuter l'application complète, utiliser plutôt le fichier Compose fourni.

### 3.1 Préparer la configuration

Linux/macOS :

```bash
cp .env.delivery.example .env.delivery
```

Windows PowerShell :

```powershell
Copy-Item .env.delivery.example .env.delivery
```

Ne pas écraser un `.env.delivery` déjà configuré. Remplacer dans ce fichier :

- `MYSQL_ROOT_PASSWORD` ;
- `DB_PASSWORD` ;
- `JWT_SECRET`, avec au moins 64 caractères ASCII.

Les autres variables contrôlent la livraison :

| Variable | Rôle |
| --- | --- |
| `IMAGE_REPO` | Dépôt commun aux tags backend et frontend ; défaut : `docker.io/dgexter/smartcampus` |
| `IMAGE_TAG=main` | Utilise `backend-main` et `frontend-main` |
| `IMAGE_TAG=sha-<12 caractères>` | Fige les deux images sur le même commit Jenkins |
| `DELIVERY_PORT=3001` | Port local du frontend |
| `DEV_SEED_PASSWORD=1234` | Mot de passe initial des comptes de démonstration |

Pour reproduire exactement le build Jenkins no 7, utiliser :

```text
IMAGE_REPO=docker.io/dgexter/smartcampus
IMAGE_TAG=sha-e565095fe0cc
```

### 3.2 Télécharger et démarrer

Depuis la racine :

```bash
docker compose --env-file .env.delivery -f docker-compose.delivery.yml pull
docker compose --env-file .env.delivery -f docker-compose.delivery.yml up -d --wait
docker compose --env-file .env.delivery -f docker-compose.delivery.yml ps
```

`--wait` attend que MySQL, l'API et le frontend passent leurs contrôles de santé. Ouvrir ensuite :

```text
http://localhost:3001
```

Nginx sert le frontend et relaie `/api/` vers `api:8080`. L'API et MySQL restent uniquement sur le réseau Compose et ne publient pas leurs ports sur la machine.

Pour interroger directement la santé du backend depuis le réseau Compose :

```bash
docker compose --env-file .env.delivery -f docker-compose.delivery.yml \
  exec frontend wget -qO- http://api:8080/health
```

Le profil `dev` et `DEV_SEED_ENABLED=true` initialisent les comptes et salles de démonstration dans le volume propre à cette livraison.

### 3.3 Logs, mise à jour et arrêt

```bash
# Suivre tous les logs
docker compose --env-file .env.delivery -f docker-compose.delivery.yml logs -f

# Récupérer une version plus récente après modification de IMAGE_TAG
docker compose --env-file .env.delivery -f docker-compose.delivery.yml pull
docker compose --env-file .env.delivery -f docker-compose.delivery.yml up -d --wait

# Arrêter et supprimer les conteneurs/réseaux, mais conserver la base
docker compose --env-file .env.delivery -f docker-compose.delivery.yml down
```

Le projet Compose `smartcompus-delivery` utilise le volume `delivery-mysql-data`, indépendant des données de développement. Ajouter `-v` à `down` supprime définitivement ce volume.

## 4. Exécuter uniquement le backend avec Kubernetes

Ce mode reproduit le TP : MySQL et trois répliques du backend sont déployés dans Minikube. Le frontend n'est pas déployé. Le Service du backend est interne au cluster et l'accès local utilise `kubectl port-forward`.

### 4.1 Prérequis

- Docker en cours d'exécution ;
- Minikube ;
- `kubectl` ;
- au moins 2 CPU et 4 Gio de mémoire disponibles pour Minikube ;
- accès réseau au registre public `docker.io/dgexter/smartcampus`.

Vérifier les outils :

```bash
docker version
minikube version
kubectl version --client
```

### 4.2 Préparer les Secrets Kubernetes

Le vrai fichier de secrets est local et ignoré par Git.

Linux/macOS :

```bash
cp k8s/secret.yaml.example k8s/secret.yaml
```

Windows PowerShell :

```powershell
Copy-Item k8s/secret.yaml.example k8s/secret.yaml
```

Éditer `k8s/secret.yaml` et remplacer toutes les valeurs `replace-with-...`. Ne jamais publier ce fichier ni afficher ses valeurs dans une capture. Le mot de passe `DB_PASSWORD` doit être identique pour le backend et l'utilisateur MySQL.

### 4.3 Démarrer le cluster

```bash
minikube start --driver=docker --cpus=2 --memory=4096
minikube status
kubectl get nodes
```

Le nœud `minikube` doit être `Ready`. Un profil existant arrêté est repris par `minikube start` avec ses ressources et volumes.

### 4.4 Déployer le namespace, la configuration et MySQL

Appliquer les manifestes dans cet ordre :

```bash
kubectl apply -f k8s/00-namespace.yaml
kubectl apply -f k8s/configmap.yaml
kubectl apply -f k8s/secret.yaml
kubectl apply -f k8s/mysql.yaml
```

Attendre MySQL :

```bash
kubectl rollout status statefulset/mysql -n smartcampus --timeout=180s
kubectl get pod mysql-0 -n smartcampus -o wide
kubectl get pvc,service -n smartcampus -o wide
```

MySQL est géré par un StatefulSet d'une réplique. Son PVC `mysql-data-mysql-0` conserve `/var/lib/mysql` même si `mysql-0` est recréé.

Lors de la première création du PVC, la base est vide. Le profil Spring `dev` crée ou met à jour le schéma, mais `DEV_SEED_ENABLED=false` désactive les comptes et données de démonstration. Cette désactivation évite que les trois répliques tentent d'insérer simultanément les mêmes données. Elle n'empêche ni le backend de démarrer ni de communiquer avec MySQL.

### 4.5 Déployer les trois répliques du backend

```bash
kubectl apply -f k8s/deployment.yaml
kubectl apply -f k8s/service.yaml
kubectl rollout status deployment/smartcampus -n smartcampus --timeout=300s
```

Vérifier l'état :

```bash
kubectl get deployment,statefulset,pods,services,pvc -n smartcampus -o wide
```

Le résultat attendu est :

- Deployment `smartcampus` à `3/3` ;
- trois Pods backend `Running` et `1/1` ;
- `mysql-0` `Running` et `1/1` ;
- PVC MySQL `Bound` ;
- Services `smartcampus` et `mysql` présents.

Le manifeste est fixé sur l'image de référence du TP :

```text
docker.io/dgexter/smartcampus:backend-sha-9ecceb067ad4
```

L'image est publique ; aucun `imagePullSecret` n'est requis.

### 4.6 Accéder au backend

Garder cette commande ouverte dans un terminal :

```bash
kubectl port-forward service/smartcampus -n smartcampus 8080:80
```

Dans un deuxième terminal :

```bash
curl -i http://localhost:8080/health
```

Une réponse HTTP `200` avec `status: UP` confirme que le Service, les endpoints et les sondes fonctionnent. Le port-forward s'arrête avec `Ctrl+C`.

Comme le frontend et le jeu de données de démonstration ne sont pas déployés dans ce mode, ce test porte sur l'API backend et son endpoint de santé, pas sur un parcours de connexion graphique.

### 4.7 Déployer la version v2 ou revenir en arrière

La seconde image valide construite pendant le TP est :

```text
docker.io/dgexter/smartcampus:backend-sha-e565095fe0cc
```

Pour effectuer une mise à jour progressive :

```bash
kubectl set image deployment/smartcampus \
  smartcampus=docker.io/dgexter/smartcampus:backend-sha-e565095fe0cc \
  -n smartcampus
kubectl rollout status deployment/smartcampus -n smartcampus --timeout=300s
kubectl rollout history deployment/smartcampus -n smartcampus
```

La réponse `/health` de v2 contient `release: v2`. Pour restaurer la révision précédente :

```bash
kubectl rollout undo deployment/smartcampus -n smartcampus
kubectl rollout status deployment/smartcampus -n smartcampus --timeout=300s
```

### 4.8 Diagnostic

```bash
# Vue globale
kubectl get pods -n smartcampus -o wide

# Événements et erreurs de sondes/d'image
kubectl describe pod <nom-du-pod> -n smartcampus

# Logs du backend
kubectl logs <nom-du-pod-backend> -n smartcampus -c smartcampus --tail=200

# Logs de l'init container qui attend MySQL
kubectl logs <nom-du-pod-backend> -n smartcampus -c wait-for-mysql --tail=100

# Événements récents du namespace
kubectl get events -n smartcampus --sort-by=.metadata.creationTimestamp
```

Repères de diagnostic :

| Symptôme | Première vérification |
| --- | --- |
| `ImagePullBackOff` | Tag de l'image, accès à Docker Hub et DNS depuis Minikube |
| `CrashLoopBackOff` | Logs du conteneur applicatif |
| Pod non `Ready` | `/health`, readiness probe et événements du Pod |
| Init container bloqué | État de `mysql-0`, Service DNS `mysql` et logs `wait-for-mysql` |
| Service inaccessible | Labels, sélecteur, EndpointSlice, ports et port-forward |

### 4.9 Arrêter ou supprimer le cluster

Pour arrêter Minikube tout en conservant le cluster, les workloads et le PVC :

```bash
minikube stop
```

Pour le reprendre plus tard :

```bash
minikube start
```

La commande suivante est destructive et ne doit être utilisée que si les données ne sont plus nécessaires :

```bash
minikube delete
```

## 5. Contribuer et vérifier

Partir du dépôt partagé à jour et créer une branche liée à un ticket Jira (`feature/SC-xx-description`). Adapter les éléments utiles du ZIP de référence dans ce clone, tester, pousser la branche et ouvrir une PR. Après vérification locale et résolution des éventuels conflits, l’auteur peut fusionner sa PR. GitHub notifie alors le Jenkins de l’équipe, qui teste et construit le nouveau `main` ; consulter son résultat avant de mettre Jira à jour. Une PR doit être validée séparément si l’on veut un contrôle CI avant fusion. Le ZIP sert de référence ; les contributions passent par le dépôt partagé.

Vérification backend, depuis `backend/`.

Linux/macOS :

```bash
sh ./mvnw -B clean verify
```

Windows PowerShell :

```powershell
.\mvnw.cmd -B clean verify
```

Les tests couvrent l’initialisation des comptes/rôles, les salles et les réservations avec H2. Ils ne constituent pas une couverture complète de l’authentification ou des parcours navigateur. Frontend, depuis `frontend/` : `npm ci`, puis `npm run build`.

Documentation complémentaire : [contrat API](docs/API-CONTRACT.md), [vérifications](docs/VALIDATION.md), [validation sur une seconde machine](docs/SC-33-SECOND-MACHINE-VALIDATION.md), [origine](docs/SOURCE.md) et [périmètre de la base](docs/CLEANUP.md).
