# Contrat API SmartCampus

## Connexion

`POST /api/auth/login` accepte `{ "email": "...", "password": "..." }` et retourne `token`, `email` et `authorities`. Les rôles sont `ROLE_ETUDIANT`, `ROLE_PROFESSEUR` et `ROLE_ADMIN`. Les autres routes ci-dessous exigent `Authorization: Bearer <token>`.

`POST /api/auth/verifier_token` vérifie la session. La déconnexion efface la session de l’onglet. Le JWT reste valable jusqu’à expiration pour un compte actif.

## Salles et réservations

| Méthode | Route | Résultat |
| --- | --- | --- |
| GET | `/api/rooms` | Salles actives triées par nom. Filtres facultatifs `name` et `minCapacity`. |
| GET | `/api/rooms/available` | Même recherche avec `startAt` et `endAt` obligatoires. Exclut les salles occupées. |
| POST | `/api/reservations` | Envoyer `roomId`, `startAt` et `endAt`. Réponse 201 avec la réservation. Le serveur détermine le propriétaire et le statut. |
| GET | `/api/reservations/mine` | Historique personnel par date de début croissante. |
| POST | `/api/reservations/{id}/cancel` | Le propriétaire peut annuler une demande ou une réservation confirmée avant son début. |
| GET | `/api/dashboard` | Nombre de salles actives et de réservations personnelles tous statuts confondus. L’administrateur voit aussi les effectifs et `pendingCount`. |

### Administration

| Méthode | Route | Résultat |
| --- | --- | --- |
| GET | `/api/admin/reservations/pending` | Demandes à venir en attente, les plus proches en premier. |
| POST | `/api/admin/reservations/{id}/approve` | Confirme une demande en attente pour une salle active. |
| POST | `/api/admin/reservations/{id}/reject` | Refuse une demande en attente et libère la salle. |

Une réservation contient `id`, `roomId`, `roomName`, `ownerEmail`, `startAt`, `endAt` et `status`. Les réponses de décision et d’annulation renvoient la réservation mise à jour.

## Règles métier

- Les dates ISO 8601 incluent le décalage horaire. L’interface utilise l’heure de Casablanca. Le début doit être futur et précéder la fin.
- Une demande étudiante ou enseignante est `PENDING`. Une approbation ou une réservation de l’administrateur donne `ACTIVE`. Ces deux statuts bloquent le créneau. Deux créneaux adjacents sont autorisés.
- À l’heure de début, une demande encore `PENDING` est considérée comme expirée. Son statut en base reste inchangé. Elle disparaît de la file et libère la salle. Une réservation `ACTIVE` reste occupée jusqu’à sa fin.
- `CANCELLED` et `REJECTED` sont définitifs. Créer une autre demande pour réserver à nouveau.
- La création verrouille la salle avant de vérifier les conflits. Une décision ou une annulation verrouille la réservation pour empêcher des modifications concurrentes incompatibles.

Une liste vide vaut `[]`. Les codes d’erreur sont 400 (saisie), 401 (connexion), 403 (droits), 404 (ressource absente ou salle inactive à la création) et 409 (conflit de créneau ou changement d’état impossible).
