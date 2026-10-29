# SmartCampus

Backend Spring Boot/Maven (`backend/`), frontend React/Vite (`frontend/`) et MySQL local dans Docker. Le projet propose l’authentification, la consultation des salles et la gestion des réservations.

Les tâches et leur suivi restent dans [Jira](https://aymanehajry4.atlassian.net/jira/software/projects/SC/boards/3/backlog).

## Prérequis

- Docker Desktop démarré en mode conteneurs Linux, avec Docker Compose v2.
- JDK 17 ou compatible (cible Java 17), Maven ou le wrapper fourni dans `backend/`.
- Node.js 22 et npm. Les ports locaux 3307 (MySQL), 8080 (Jenkins), 8081 (API) et 3000 (frontend) doivent être libres.

## 1. Préparer la configuration locale

Depuis la racine du projet, dans PowerShell :

```powershell
Copy-Item .env.example .env
Copy-Item frontend/.env.example frontend/.env.local
```

Ouvrir `.env` et remplacer les trois valeurs `replace-with-...` :

- `MYSQL_ROOT_PASSWORD` : mot de passe root MySQL, réservé à l’administration locale.
- `DB_PASSWORD` : mot de passe de l’utilisateur applicatif `smartcampus`.
- `JWT_SECRET` : secret aléatoire d’au moins 64 caractères ASCII.

Utiliser des valeurs différentes pour ces secrets. Pour générer une valeur aléatoire dans PowerShell (répéter pour chaque secret) :

```powershell
$secretBytes = New-Object byte[] 48
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($secretBytes)
[Convert]::ToBase64String($secretBytes)
$rng.Dispose()
```

Garder la syntaxe `CLE=valeur`, sans guillemets, sans espaces autour de `=`. Les valeurs Base64 produites ci-dessus conviennent aux deux lecteurs : Spring et Compose. `.env` et `frontend/.env.local` sont ignorés par Git ; chaque membre crée ses propres fichiers. Ne pas écraser un `.env` déjà configuré.

`DB_URL` pointe vers `localhost:3307`, car le backend tourne sur la machine. Les options de cette URL sont réservées à cette base de développement locale. Le frontend utilise `VITE_API_URL=http://localhost:8081` dans `frontend/.env.local`.

## 2. Démarrer l’infrastructure de développement

Toujours depuis la racine :

```powershell
docker compose up -d
docker compose ps
```

`docker-compose.yml` démarre seulement MySQL et Jenkins. Le backend se lance dans IntelliJ et le frontend avec `npm run dev` : les changements ne demandent pas de reconstruire les images applicatives.

Configuration à la racine : `docker-compose.yml`. Image officielle : `mysql:8.4.11`. Compose crée la base `smartcampus`, son utilisateur, le réseau bridge et le volume nommé `mysql-data`, monté dans `/var/lib/mysql`. Le port est publié uniquement sur `127.0.0.1:3307`. Dans IntelliJ, une connexion SQL éventuelle utilise `localhost`, port `3307`, base/utilisateur `smartcampus` et `DB_PASSWORD`.

## 3. Démarrer le backend

Dans un terminal, depuis la racine :

```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Si Maven est installé, `mvn` peut remplacer `.\mvnw.cmd`. Dans IntelliJ : importer `backend/pom.xml` comme projet Maven, choisir le JDK, puis lancer `ma.smartcampus.SmartCampusApplication` avec le profil actif `dev` et le dossier de travail `backend/` (la racine fonctionne également pour la lecture de `.env`).

Le profil `dev` crée/met à jour les tables avec Hibernate. Ensuite `config/DataInitializer.java` crée les rôles manquants et les comptes suivants :

| Compte | E-mail | Mot de passe initial |
| --- | --- | --- |
| Administrateur | `admin@smartcompus.com` | `1234` |
| Personnel / professeur | `professeur@smartcompus.com` | `1234` |
| Étudiant | `etudiant@smartcompus.com` | `1234` |

Le mot de passe de démonstration est configuré par `DEV_SEED_PASSWORD=1234` dans `.env` (modifiable ; 4 caractères minimum, 72 octets UTF-8 maximum). Ces comptes sont réservés au profil local `dev`.

Les mots de passe sont stockés avec BCrypt et ne sont pas imprimés dans les logs. Un redémarrage ne duplique pas les données et ne modifie pas les comptes existants. Changer `DEV_SEED_PASSWORD` ne réinitialise donc pas leur mot de passe. `DEV_SEED_ENABLED=false` désactive l’initialisation ; aucun compte de démonstration n’est créé hors profil `dev`.

Attendre le message `Started SmartCampusApplication` **et** `Development seed ready` avant de se connecter. L’API écoute sur `http://localhost:8081` ; sa racine n’est pas une page web. La connexion utilise `POST /api/auth/login` avec `email` et `password`.

## 4. Démarrer le frontend

Dans un deuxième terminal, depuis la racine :

```powershell
cd frontend
npm ci
npm run dev
```

Ouvrir `http://localhost:3000` et se connecter avec un compte ci-dessus. `frontend/vite.config.js` fixe le port 3000 et refuse de changer de port si celui-ci est occupé. Le port fixe correspond à l’origine CORS configurée dans `.env`.

## Arrêter et reprendre

- Arrêter les terminaux backend/frontend avec `Ctrl+C`.
- Depuis la racine, `docker compose stop` arrête l’infrastructure ; `docker compose up -d` la relance.
- `docker compose down` retire les conteneurs et le réseau mais conserve le volume et les données.
- `docker compose down -v` efface définitivement la base locale : à réserver à une remise à zéro volontaire.

Les variables `MYSQL_*` servent au premier démarrage d’un volume vide. Modifier un mot de passe MySQL dans `.env` après création du volume ne change pas celui enregistré en base. Garder les valeurs existantes ou modifier volontairement le compte MySQL ; recréer le volume n’est une option que si ses données peuvent être perdues.

## Jenkins et publication privée GHCR (SC-19 / SC-21)

Jenkins écoute sur `http://localhost:8080` ; `jenkins-data` conserve ses réglages et ses builds. Le Dockerfile `infra/jenkins/Dockerfile` ajoute Docker CLI et Buildx. Le socket Docker Desktop est monté pour permettre la construction des images : les jobs Jenkins ont donc le contrôle de ce moteur, à réserver au code de confiance de l’équipe. Jenkins conserve son utilisateur non-root et son volume existant. Lors d’une mise à jour de ce Dockerfile : `docker compose up -d --build jenkins`. Sur Linux, renseigner `DOCKER_GID` dans `.env` si le groupe du socket diffère du groupe 0 utilisé par défaut pour Docker Desktop.

Installer le plugin **NodeJS**, puis ajouter dans **Manage Jenkins > Tools** une installation nommée exactement `NodeJS 22.16.0`, version `22.16.0`. Le wrapper fournit Maven 3.9.9 et l’image Jenkins contient le JDK 21 pour compiler Java 17.

Job **Pipeline**, définition **Pipeline script from SCM**, Git, dépôt privé du groupe, credential SSH existant et Script Path `Jenkinsfile`. La branche habituelle est `*/main`. Sélectionner temporairement une branche de contribution pour la vérifier avant fusion ; la publication est réservée à `main`.

Flux : **Checkout → Test → Build → Archive artifacts → Build images → Publish images**. Maven teste le backend puis produit le JAR sans rejouer les tests. Vite génère `dist/` avec une URL d’API relative ; Nginx relaie `/api/` vers le backend. Les Dockerfiles copient uniquement le JAR et `dist/` de cette exécution, sans recompilation. Les tests backend utilisent H2 ; aucun test frontend n’est encore défini.

Images : `ghcr.io/0xshazam/smartcompus-backend` et `ghcr.io/0xshazam/smartcompus-frontend`. Chaque publication utilise `sha-<12 caractères du commit>` et met à jour `main`. Les labels indiquent le dépôt et la révision. GHCR crée les nouveaux packages privés par défaut : vérifier leur visibilité et leur association au dépôt privé dans GitHub **Packages**, ainsi que les accès de l’équipe.

Dans GitHub, créer un **Personal access token (classic)** avec `write:packages` (lecture incluse), sans `delete:packages`. Dans **Manage Jenkins > Credentials**, ajouter un credential **Username with password**, utilisateur `0xshazam`, mot de passe = token, ID **`ghcr-smartcompus`**. Le token reste dans Jenkins, jamais dans Git ou dans le chat. Il est distinct du credential SSH.

**Poll SCM**, avec `* * * * *`, vérifie la branche configurée chaque minute. Le paramètre `PUBLISH_IMAGES` désactive la publication si besoin. Les artefacts applicatifs sont archivés avant les étapes Docker ; `images.env` et les deux fichiers de livraison le sont après publication réussie. Ce polling n’est pas un contrôle GitHub obligatoire sur chaque PR.

## Exécuter la version livrée, sans compiler

Récupérer seulement `docker-compose.delivery.yml` et `.env.delivery.example`. Aucun code source, Maven ou Node.js n’est nécessaire. Après publication des images :

```powershell
Copy-Item .env.delivery.example .env.delivery
# Remplir les trois secrets replace-with-... dans .env.delivery.
docker login ghcr.io -u VOTRE_COMPTE_GITHUB
docker compose --env-file .env.delivery -f docker-compose.delivery.yml pull
docker compose --env-file .env.delivery -f docker-compose.delivery.yml up -d --wait
```

Saisir pour GHCR un token personnel `read:packages` d’un compte autorisé à lire les packages privés. Chaque membre utilise son propre token ; ne pas partager celui de Jenkins.

Ouvrir `http://localhost:3001`. Frontend, API et MySQL utilisent un projet Compose distinct, avec un réseau et un volume dédiés. L’API et MySQL n’exposent aucun port sur l’hôte. La démonstration utilise le profil `dev` pour initialiser les comptes et les salles ; les e-mails sont ceux du tableau ci-dessus, avec le mot de passe `DEV_SEED_PASSWORD` de `.env.delivery`.

`IMAGE_TAG=main` suit la dernière livraison ; `IMAGE_TAG=sha-...` fixe les deux images au même commit. `DELIVERY_PORT` modifie le port web. Cette configuration est une démonstration locale, pas un déploiement de production. MySQL est conservé pour rester cohérent avec le projet.

Logs : `docker compose --env-file .env.delivery -f docker-compose.delivery.yml logs -f`. Arrêt : même commande Compose suivie de `down`. Le volume de livraison est conservé et ne contient pas les données de développement.

## Vérifier avant de partager une modification

Backend, depuis `backend/` :

```powershell
.\mvnw.cmd -B clean verify
```

Les tests d’initialisation utilisent H2 en mémoire : ils ne dépendent pas du Docker ni du `.env` local et ne touchent pas la base MySQL. Ils vérifient les rôles/comptes, BCrypt, la préservation des modifications, l’absence de doublons et la restriction au développement. Ils ne remplacent pas les futurs tests métier complets de connexion, salles et réservations.

Frontend, depuis `frontend/` : `npm ci`, puis `npm run build`.

Après création du dépôt du groupe : cloner ce dépôt à jour, créer une branche liée au ticket (`feature/SC-xx-description`), adapter les éléments utiles de l’archive de référence, tester localement, pousser la branche et ouvrir une PR. Quand le pipeline du dernier commit est vert et la branche à jour avec `main`, l’auteur peut fusionner sa PR. Mettre ensuite le ticket Jira à jour. Le ZIP de référence reste une aide distincte du dépôt partagé.

Documentation complémentaire : `docs/API-CONTRACT.md` (API), `docs/VALIDATION.md` (contrôles réalisés), `docs/SC-33-SECOND-MACHINE-VALIDATION.md` (prise en main sur une seconde machine), `docs/SOURCE.md` et `docs/CLEANUP.md` (origine et périmètre).
