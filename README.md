# SmartCampus

Application de réservation de salles réalisée pour le module **Écosystème DevOps** à l’ENSA Khouribga. Les étudiants et les professeurs consultent les salles disponibles et envoient des demandes. L’administration les approuve ou les refuse.

[Rapport final](rapports/Rapport-final-SmartCampus.pdf) · [Rapports des TP 1 à 7](rapports/)

## Essayer l’application

Il suffit d’avoir Git et Docker Desktop avec Compose v2. Depuis PowerShell, cloner le dépôt et préparer la configuration de livraison.

```powershell
git clone https://github.com/0xshazam/SmartCompus.git
cd SmartCompus
if (-not (Test-Path .env.delivery)) { Copy-Item .env.delivery.example .env.delivery }
```

Dans `.env.delivery`, choisir `MYSQL_ROOT_PASSWORD` et `DB_PASSWORD`, puis renseigner un `JWT_SECRET` aléatoire d’au moins 64 caractères ASCII. Définir `IMAGE_TAG=sha-d0820360c4f4` pour utiliser la paire d’images du [déploiement vérifié](docs/DEPLOYMENT.md#livrer-sur-azure). Garder les mots de passe MySQL entre deux démarrages du même volume.

```powershell
docker compose --env-file .env.delivery -f docker-compose.delivery.yml up -d
docker compose --env-file .env.delivery -f docker-compose.delivery.yml ps
```

Quand les services sont prêts, ouvrir [localhost:3001](http://localhost:3001). Compose récupère les images publiques sur [Docker Hub](https://hub.docker.com/r/dgexter/smartcampus). Une base neuve initialise les comptes suivants avec le mot de passe local `1234`.

| Rôle | Adresse |
| --- | --- |
| Étudiant | `etudiant@smartcompus.com` |
| Professeur | `professeur@smartcompus.com` |
| Administrateur | `admin@smartcompus.com` |

### Tester une demande de réservation

1. Connectez-vous comme étudiant ou professeur. Dans **Salles**, choisissez un créneau futur et envoyez une demande.
2. Ouvrez un deuxième onglet et connectez-vous comme admin. Dans **Demandes**, actualisez puis approuvez la demande.
3. Revenez au premier onglet. Dans **Réservations**, actualisez pour voir la confirmation, puis annulez avant le début du créneau.

Pour arrêter la livraison en conservant la base locale et la retrouver au prochain démarrage, utiliser la commande suivante.

```powershell
docker compose --env-file .env.delivery -f docker-compose.delivery.yml down
```

## Développer depuis le code

Avec Java 17 et Node.js 22, copier les fichiers d’exemple utiles. Dans `.env`, renseigner les deux mots de passe MySQL et le secret JWT comme ci-dessus. La base de développement a son propre volume.

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
if (-not (Test-Path frontend/.env.local)) { Copy-Item frontend/.env.example frontend/.env.local }
docker compose up -d mysql
docker compose ps mysql
```

Attendre l’état `healthy`, puis ouvrir deux terminaux à la racine.

```powershell
cd backend
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

```powershell
cd frontend
npm ci
npm run dev
```

Ouvrir [Vite sur le port 3000](http://localhost:3000). L’API écoute sur [8081](http://localhost:8081/health). Pour arrêter le développement, fermer les deux processus puis lancer `docker compose down` à la racine.

## Livraison et pipeline

Un push sur `main` déclenche Jenkins via le webhook GitHub et ngrok lorsque la CI est en ligne. Le job Azure exécute les tests et réutilise chaque image déjà publiée pour les mêmes sources. Il construit et publie uniquement les images manquantes. Pour une démo, choisir `START` dans `AZURE_ACTION` puis `PAUSE` à la fin. Terraform gère la VM et son réseau. Ansible configure K3s et déploie React, Spring Boot et MySQL. Traefik sert l’adresse HTTPS et Nginx relaie `/api` vers Spring Boot.

Suivre le [guide de déploiement](docs/DEPLOYMENT.md) pour configurer Jenkins, livrer sur Azure, arrêter ou redémarrer la VM et utiliser Minikube. La [démo HTTPS](https://smartcampus-5856bba4.spaincentral.cloudapp.azure.com) est accessible quand la VM de l’équipe est démarrée.

[Contrat API](docs/API-CONTRACT.md) · [Tests](docs/VALIDATION.md) · [Origine du projet](docs/SOURCE.md)

**Équipe** · Yasser Moudrik, Aymen Hajry et Amine Moufakkir · [Suivi Jira](https://aymanehajry4.atlassian.net/jira/software/projects/SC/boards/3/backlog)
