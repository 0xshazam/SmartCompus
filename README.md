# SmartCampus

Backend Spring Boot/Maven (`backend/`), frontend React/Vite (`frontend/`) et MySQL local dans Docker. Le projet propose l’authentification, la consultation des salles et la gestion des réservations.

Les tâches et leur suivi restent dans [Jira](https://aymanehajry4.atlassian.net/jira/software/projects/SC/boards/3/backlog).

## Prérequis

- Docker Desktop démarré en mode conteneurs Linux, avec Docker Compose v2.
- JDK 17 ou compatible (cible Java 17), Maven ou le wrapper fourni dans `backend/`.
- Node.js 22 et npm. Les ports locaux 3307 (MySQL), 8081 (API) et 3000 (frontend) doivent être libres.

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

## 2. Démarrer MySQL

Toujours depuis la racine :

```powershell
docker compose up -d --wait mysql
docker compose ps
```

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
- Depuis la racine, `docker compose stop` arrête MySQL ; `docker compose up -d --wait mysql` le relance.
- `docker compose down` retire les conteneurs et le réseau mais conserve le volume et les données.
- `docker compose down -v` efface définitivement la base locale : à réserver à une remise à zéro volontaire.

Les variables `MYSQL_*` servent au premier démarrage d’un volume vide. Modifier un mot de passe MySQL dans `.env` après création du volume ne change pas celui enregistré en base. Garder les valeurs existantes ou modifier volontairement le compte MySQL ; recréer le volume n’est une option que si ses données peuvent être perdues.

## Jenkins local et pipeline CI (SC-19)

Depuis la racine : `docker compose up -d jenkins`, puis ouvrir `http://localhost:8080` et terminer l’installation initiale. Le volume `jenkins-data` conserve la configuration et les builds. Jenkins utilise le port local 8080 ; le service Docker `api` publie son port interne 8080 sur `127.0.0.1:8081`, comme le backend lancé depuis IntelliJ. Utiliser un seul mode de lancement du backend à la fois.

Installer le plugin **NodeJS** dans **Manage Jenkins > Plugins**. Dans **Manage Jenkins > Tools > NodeJS installations**, ajouter une installation nommée exactement `NodeJS 22.16.0`, activer l’installation automatique et choisir la version `22.16.0`. Le wrapper du projet fournit Maven 3.9.9 ; le JDK 21 est déjà présent dans l’image Jenkins et compile la cible Java 17.

Créer un job de type **Pipeline**, choisir **Pipeline script from SCM**, puis **Git** : dépôt du groupe, credentials autorisés à lire ce dépôt privé, branche à vérifier et Script Path `Jenkinsfile`. Utiliser la branche `*/main` et le fichier `Jenkinsfile` à la racine. Les credentials Jenkins sont configurés séparément de ceux de Git sur le PC.

Lancer **Build Now**. Le pipeline récupère le commit, compile et teste le backend (`clean test`), puis produit le JAR sans rejouer les tests (`package -DskipTests`) et construit le frontend. Un échec des tests empêche le stage Build. Les rapports JUnit sont publiés ; après succès, le JAR et `frontend/dist/` sont archivés avec empreintes. Aucun test frontend n’est défini pour le moment. Les tests backend utilisent H2 ; les serveurs frontend/backend et MySQL ne sont pas nécessaires à ces contrôles.

Pour déclencher automatiquement le job local, activer **Poll SCM** dans **Configure > Triggers** et saisir `* * * * *` : Jenkins vérifie GitHub chaque minute et lance un build si la branche surveillée a changé. Ce mécanisme ne nécessite pas de webhook accessible depuis Internet. Les contrôles GitHub obligatoires sur les PR restent à configurer séparément.

## Vérifier avant de partager une modification

Backend, depuis `backend/` :

```powershell
.\mvnw.cmd -B clean verify
```

Les tests d’initialisation utilisent H2 en mémoire : ils ne dépendent pas du Docker ni du `.env` local et ne touchent pas la base MySQL. Ils vérifient les rôles/comptes, BCrypt, la préservation des modifications, l’absence de doublons et la restriction au développement. Ils ne remplacent pas les futurs tests métier complets de connexion, salles et réservations.

Frontend, depuis `frontend/` : `npm ci`, puis `npm run build`.

Après création du dépôt du groupe : cloner ce dépôt à jour, créer une branche liée au ticket (`feature/SC-xx-description`), adapter les éléments utiles de l’archive de référence, tester localement, pousser la branche et ouvrir une PR. Quand le pipeline du dernier commit est vert et la branche à jour avec `main`, l’auteur peut fusionner sa PR. Mettre ensuite le ticket Jira à jour. Le ZIP de référence reste une aide distincte du dépôt partagé.

Documentation complémentaire : `docs/API-CONTRACT.md` (API), `docs/VALIDATION.md` (contrôles réalisés), `docs/SC-33-SECOND-MACHINE-VALIDATION.md` (prise en main sur une seconde machine), `docs/SOURCE.md` et `docs/CLEANUP.md` (origine et périmètre).
