# SmartCompus — Écosystème DevOps

Étude de cas du module **Écosystème DevOps — ENSA Khouribga** : une application de campus construite progressivement et suivie dans Jira, de Git/GitHub à Jenkins et Docker.

Fonctionnalités présentes : connexion/déconnexion, catalogue des salles avec recherche et disponibilité par créneau, création de réservations, consultation et annulation de ses réservations.

Équipe : **Yasser Moudrik, Aymen Hajry et Amine Moufakkir**.
Les tâches et leur avancement sont suivis dans [Jira](https://aymanehajry4.atlassian.net/jira/software/projects/SC/boards/3/backlog).

## Comprendre les deux modes

| Objectif | Démarrage | Accès |
| --- | --- | --- |
| Développer et modifier le code | MySQL et Jenkins dans Docker ; Spring Boot et Vite sur la machine | Application : `http://localhost:3000`, API : `http://localhost:8081` |
| Tester la version livrée | Images frontend/backend publiées sur Docker Hub, avec leur propre MySQL | Application : `http://localhost:3001` |

`docker-compose.yml` contient l’infrastructure de développement. `docker-compose.delivery.yml` contient l’application livrée. Les deux ont des réseaux et volumes distincts ; ils peuvent fonctionner en parallèle.

```text
backend/                    API Spring Boot, tests, Maven et Dockerfile du JAR
frontend/                   Interface React/Vite et Dockerfile Nginx de dist/
infra/jenkins/              Image Jenkins avec Docker CLI et Buildx
Jenkinsfile                 Tests, artefacts, construction et publication des images
docker-compose.yml          MySQL + Jenkins pour développer
docker-compose.delivery.yml Frontend + API + MySQL pour tester la livraison
docs/                       Contrat API et notes techniques
```

## 1. Développer localement

### Prérequis et configuration

Docker Desktop en mode conteneurs Linux avec Compose v2, **JDK 17 ou compatible** (cible Java 17), **Node.js 22** et npm. Maven est fourni par le wrapper. Dans IntelliJ, ouvrir la racine et importer `backend/pom.xml` comme projet Maven.

Pour une première installation, ouvrir PowerShell dans le dossier où placer le projet :

```powershell
git clone git@github.com:0xshazam/SmartCompus.git
cd SmartCompus
Copy-Item .env.example .env
Copy-Item frontend/.env.example frontend/.env.local
```

Si le dépôt est déjà cloné, partir de son dossier. Ne pas écraser des fichiers de configuration existants.

Dans `.env`, remplacer les valeurs `replace-with-...` de `MYSQL_ROOT_PASSWORD`, `DB_PASSWORD` et `JWT_SECRET`. Utiliser des secrets différents ; le secret JWT doit contenir au moins 64 caractères ASCII. Pour générer une valeur, répéter si nécessaire :

```powershell
$secretBytes = New-Object byte[] 48
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($secretBytes)
[Convert]::ToBase64String($secretBytes)
$rng.Dispose()
```

Conserver la syntaxe `CLE=valeur`, sans espaces autour de `=` ni guillemets. `.env` et `frontend/.env.local` restent locaux et sont ignorés par Git.

### Lancer les services

Depuis la racine :

```powershell
docker compose up -d
docker compose ps
```

Cette commande démarre **MySQL et Jenkins**. Le backend et le frontend se lancent séparément pour travailler directement sur le code.

Dans un terminal pour le backend :

```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Ou lancer `ma.smartcampus.SmartCampusApplication` dans IntelliJ avec le profil `dev` et le dossier de travail `backend/`. Maven installé peut remplacer le wrapper.

Dans un autre terminal pour le frontend :

```powershell
cd frontend
npm ci
npm run dev
```

Ouvrir **http://localhost:3000**. Vite garde le port 3000 ; `frontend/.env.local` pointe vers l’API sur 8081.

| Service de développement | Adresse sur la machine |
| --- | --- |
| Frontend Vite | `http://localhost:3000` |
| Backend Spring Boot | `http://localhost:8081/api/...` |
| MySQL | `localhost:3307`, base/utilisateur `smartcampus`, mot de passe `DB_PASSWORD` |
| Jenkins | `http://localhost:8080` |

### Comptes de démonstration

Le profil `dev` initialise les tables, les rôles, les comptes et les salles de démonstration. Attendre `Development seed ready` avant de se connecter.

| Rôle | E-mail | Mot de passe initial |
| --- | --- | --- |
| Administrateur | `admin@smartcompus.com` | `1234` |
| Professeur | `professeur@smartcompus.com` | `1234` |
| Étudiant | `etudiant@smartcompus.com` | `1234` |

`DEV_SEED_PASSWORD` fixe le mot de passe initial (4 caractères minimum, 72 octets UTF-8 maximum). Les comptes existants sont conservés : changer cette variable ne réinitialise pas leur mot de passe. Les mots de passe sont hachés avec BCrypt. `DEV_SEED_ENABLED=false` désactive cette initialisation ; elle est limitée au profil `dev`.

Pour arrêter : `Ctrl+C` dans les terminaux applicatifs, puis `docker compose stop` à la racine. `docker compose up -d` relance l’infrastructure. Les volumes `mysql-data` et `jenkins-data` conservent la base et la configuration Jenkins. `docker compose down` les conserve aussi ; **ajouter `-v` les efface**. Les variables MySQL initialisent un volume vide : les modifier ne change pas les mots de passe d’une base existante.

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

Le dépôt Docker Hub **[hajry/smartcampus](https://hub.docker.com/r/hajry/smartcampus)** est public pour les tests du groupe. Il contient deux familles de tags :

| Image | Dernière livraison | Livraison d’un commit précis |
| --- | --- | --- |
| Backend | `hajry/smartcampus:backend-main` | `hajry/smartcampus:backend-sha-<12 caractères>` |
| Frontend | `hajry/smartcampus:frontend-main` | `hajry/smartcampus:frontend-sha-<12 caractères>` |

### Configuration d’un Jenkins local

- Au premier démarrage, terminer l’assistant sur `http://localhost:8080` et installer les plugins Pipeline, Git et **NodeJS**.
- Dans **Manage Jenkins → Tools**, créer l’installation NodeJS nommée exactement `NodeJS 22.16.0`, version `22.16.0`. Le wrapper fournit Maven 3.9.9 ; Jenkins utilise le JDK 21 pour compiler la cible Java 17.
- Créer un job **Pipeline → Pipeline script from SCM**, Git, URL `git@github.com:0xshazam/SmartCompus.git`, branche `*/main`, Script Path `Jenkinsfile`. Ajouter le credential SSH donnant accès au dépôt GitHub privé.
- Pour publier, ajouter un credential **Username with password**, ID **`dockerhub-aymen`** : compte Docker Hub autorisé à écrire dans `hajry/smartcampus` et token Docker Hub avec droit d’écriture. Le token reste dans Jenkins. Ce credential est distinct de la clé SSH GitHub ; chaque installation Jenkins doit le configurer.
- Lancer avec **Build Now**. Pour déclencher sur les changements, activer **Poll SCM** avec `* * * * *` (vérification chaque minute). Pour vérifier une contribution, sélectionner temporairement sa branche dans le job.

Jenkins archive aussi les résultats JUnit et, après publication réussie, `images.env`, `docker-compose.delivery.yml` et `.env.delivery.example`. Aucun test frontend n’est encore défini ; sa compilation est vérifiée. Le polling d’un job sur `main` ne bloque pas automatiquement les fusions GitHub.

`infra/jenkins/Dockerfile` ajoute Docker CLI et Buildx. Le socket Docker Desktop monté dans Jenkins permet aux jobs de contrôler ce moteur : utiliser uniquement le code de confiance du groupe. Jenkins garde son utilisateur non-root. Après une modification de cette image : `docker compose up -d --build jenkins`. Sur Linux, régler `DOCKER_GID` dans `.env` si le groupe du socket diffère de 0.

## 3. Tester les images livrées sans compiler

Prérequis : Docker Desktop et les fichiers `docker-compose.delivery.yml` / `.env.delivery.example`, disponibles dans le dépôt ou les artefacts Jenkins. Aucun JDK, Maven ou Node.js n’est nécessaire. **La lecture des images publiques ne nécessite pas de connexion Docker Hub.**

Depuis le dossier contenant ces deux fichiers :

```powershell
Copy-Item .env.delivery.example .env.delivery
# Remplacer MYSQL_ROOT_PASSWORD, DB_PASSWORD et JWT_SECRET dans .env.delivery.
docker compose --env-file .env.delivery -f docker-compose.delivery.yml pull
docker compose --env-file .env.delivery -f docker-compose.delivery.yml up -d --wait
docker compose --env-file .env.delivery -f docker-compose.delivery.yml ps
```

Ne pas écraser un `.env.delivery` déjà configuré. `--wait` attend que les services soient démarrés et leurs contrôles de santé validés.

Ouvrir **http://localhost:3001** et utiliser les comptes de démonstration. Nginx sert le frontend et relaie `/api/` vers `api:8080`. L’API rejoint MySQL sur le réseau Compose ; ni l’API ni MySQL ne publient de port sur la machine. Le profil `dev` initialise les données de cette démonstration locale ; ce n’est pas une configuration de production.

Dans `.env.delivery` :

- `IMAGE_TAG=main` sélectionne `backend-main` et `frontend-main`. Relancer `pull`, puis `up -d --wait` pour récupérer une nouvelle livraison.
- `IMAGE_TAG=sha-<12 caractères>` fixe les deux images au même commit. La valeur exacte est fournie dans `images.env`, archivé par Jenkins ; la reporter dans `.env.delivery`.
- `DELIVERY_PORT=3001` règle le port web et l’origine CORS correspondante.
- `DEV_SEED_PASSWORD=1234` fixe le mot de passe initial des comptes de cette base.

Logs et arrêt :

```powershell
docker compose --env-file .env.delivery -f docker-compose.delivery.yml logs -f
docker compose --env-file .env.delivery -f docker-compose.delivery.yml down
```

Le projet `smartcompus-delivery` utilise son propre volume `delivery-mysql-data`, conservé à l’arrêt, sans toucher aux données de développement.

## 4. Contribuer et vérifier

Partir du dépôt partagé à jour et créer une branche liée à un ticket Jira (`feature/SC-xx-description`). Adapter les éléments utiles du ZIP de référence dans ce clone, tester, pousser la branche et ouvrir une PR. Après validation du dernier commit par le pipeline et résolution des éventuels conflits, l’auteur peut fusionner sa PR, puis mettre Jira à jour. Le ZIP sert de référence ; les contributions passent par le dépôt partagé.

Vérification backend, depuis `backend/` :

```powershell
.\mvnw.cmd -B clean verify
```

Les tests couvrent l’initialisation des comptes/rôles, les salles et les réservations avec H2. Ils ne constituent pas une couverture complète de l’authentification ou des parcours navigateur. Frontend, depuis `frontend/` : `npm ci`, puis `npm run build`.

Documentation complémentaire : [contrat API](docs/API-CONTRACT.md), [vérifications](docs/VALIDATION.md), [validation sur une seconde machine](docs/SC-33-SECOND-MACHINE-VALIDATION.md), [origine](docs/SOURCE.md) et [périmètre de la base](docs/CLEANUP.md).
