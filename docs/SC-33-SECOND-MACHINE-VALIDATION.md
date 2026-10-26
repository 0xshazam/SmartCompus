# SC-33 — Validation sur une seconde machine

- Ticket : [SC-33](https://aymanehajry4.atlassian.net/browse/SC-33)
- Date : 26 octobre 2026
- Validateur : Amine Moufakkir
- Révision testée : `70c8529`
- Système : Arch Linux, noyau `7.2.7-arch1-1`, architecture `x86_64`

## Environnement observé

| Outil | Version |
| --- | --- |
| Java | OpenJDK 17.0.20.1 |
| Node.js | 25.9.0 |
| npm | 11.12.1 |
| Docker | 29.8.1 |
| Docker Compose | 5.5.1 |

Le projet cible Java 17 et documente Node.js 22. La validation a utilisé Java 17 et une version plus récente de Node.js, sans incompatibilité observée. Les fichiers locaux `.env` et `frontend/.env.local` ont été créés à partir des exemples et restent exclus de Git. Aucune valeur de secret n'est reproduite dans ce rapport.

## Procédure suivie

Depuis la racine du dépôt :

```bash
docker compose up -d --wait mysql
docker compose ps
```

Backend, avec le profil de développement :

```bash
cd backend
bash ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

Frontend :

```bash
cd frontend
npm ci
npm run dev
```

L'application a ensuite été ouverte sur `http://localhost:3000` et le parcours de connexion a été vérifié avec un compte de démonstration local.

## Résultats

| Vérification | Résultat |
| --- | --- |
| Démarrage de MySQL avec Docker Compose | Réussi |
| Démarrage du backend sur le port 8081 avec le profil `dev` | Réussi |
| Démarrage du frontend sur le port 3000 | Réussi |
| Connexion avec un compte de démonstration | Réussie |
| Accès à l'espace étudiant et au catalogue des salles | Réussi |
| Nouveau démarrage sans duplication des comptes et rôles existants | Réussi |
| Conservation de la session après fermeture d'une fenêtre | Comportement attendu |


## Conclusion

Les instructions de prise en main du `README.md` ont permis de démarrer SmartCampus sur cette seconde machine. Aucun blocage nécessitant une correction du code ou de la documentation n'a été trouvé pendant cette validation. Ce rapport constitue la preuve reproductible demandée par SC-33 ; les secrets locaux, jetons et mots de passe ne sont pas inclus.
