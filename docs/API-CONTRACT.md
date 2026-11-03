# Contrat API SmartCampus

Conventions communes pour relier les modules. Les endpoints ci-dessous peuvent être livrés progressivement ; le suivi des tâches reste dans Jira.

## Authentification

- `POST /api/auth/login` : corps `{ "email": "...", "password": "..." }` ; réponse `{ "token": "...", "email": "...", "authorities": [{ "authority": "ROLE_ETUDIANT" }] }`.
- `POST /api/auth/verifier_token` : vérifie le JWT envoyé dans `Authorization: Bearer <token>`.
- Rôles : ADMIN, PROFESSEUR, ETUDIANT. Les trois rôles peuvent consulter les salles et gérer leurs propres réservations.
- La déconnexion efface la session locale ; elle ne révoque pas le JWT côté serveur. Comptes de démonstration et lancement : voir le [README](../README.md).

## Modèles

- **Room** : `id`, `name`, `capacity`, `location`, `active`. Une salle est un lieu physique, distinct d'une classe pédagogique. Nom unique, capacité positive ; les salles inactives sont exclues des résultats.
- **Reservation** : `id`, `roomId`, `startAt`, `endAt`, `status` (ACTIVE ou CANCELLED). Le propriétaire est déduit du JWT côté serveur ; le client n'envoie pas de `userId`.

## Salles et réservations

Toutes ces routes nécessitent un utilisateur authentifié.

| Méthode | Route | Utilisation |
| --- | --- | --- |
| GET | `/api/rooms?name=&minCapacity=` | Catalogue trié par nom ; recherche partielle sans distinction de casse et capacité minimale positive. Filtres combinables et facultatifs. |
| GET | `/api/rooms/available?startAt=&endAt=` | Salles libres pour la période demandée. |
| POST | `/api/reservations` | Création avec `{ "roomId": 1, "startAt": "...", "endAt": "..." }` ; réponse 201 avec la réservation. |
| GET | `/api/reservations/mine` | Réservations de l'utilisateur connecté. |
| POST | `/api/reservations/{id}/cancel` | Annulation par le propriétaire ; réponse 200 avec le statut CANCELLED. |
| GET | `/api/dashboard` | Résumé en lecture seule : salles actives et réservations personnelles ; pour un administrateur, comptes étudiants et professeurs. |

## Règles communes

- Dates ISO 8601 avec décalage explicite ; comparer des instants UTC et afficher dans `Africa/Casablanca`. Le début doit précéder la fin.
- Deux réservations ACTIVE de la même salle se chevauchent si `existing.startAt < requested.endAt` et `existing.endAt > requested.startAt`. Deux créneaux adjacents sont autorisés.
- Empêcher la double réservation même en cas de requêtes simultanées ; choisir le mécanisme transactionnel lors de l'implémentation. Une requête reçoit 409 uniquement si un conflit réel est détecté.
- Une réservation annulée libère le créneau. Un utilisateur ne peut pas annuler la réservation d'un autre.

## Réponses

400 : paramètres invalides ou manquants ; 401 : authentification absente ou invalide ; 403 : utilisateur non propriétaire ; 404 : salle inconnue/inactive ou réservation introuvable ; 409 : chevauchement ou réservation déjà annulée.

Les erreurs utilisent au minimum `{ "error": "Bad Request", "message": "Explication compréhensible" }`. Un résultat vide est une liste `[]`, avec un message adapté dans l'interface.
