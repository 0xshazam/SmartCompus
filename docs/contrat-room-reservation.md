# Contrat Room / Reservation (SC-32)

Statut : proposition SC-32, à valider par l'équipe dans la PR (réponses écrites de Yasser et d'AM). Complète la section « préparatoire » de `API-CONTRACT.md`.

## Principes

- Room est un **nouveau modèle**, distinct de Classe. Classe est un groupe pédagogique (étudiants, enseignants, annonces) ; Room est un lieu physique réservable. Aucune relation entre les deux.
- L'identité de l'auteur d'une réservation est **déduite du jeton** (principal authentifié). Le client n'envoie jamais `userId`.
- Rôles : tout utilisateur authentifié (ETUDIANT, PROFESSEUR, ADMIN) peut consulter les salles, réserver, lister et annuler **ses** réservations.
- Dates : ISO 8601 avec décalage explicite (`2026-10-22T09:00:00+01:00` ou `...Z`). Stockage en instants (UTC). Affichage en `Africa/Casablanca` ; ne pas coder `+01:00` en dur, le décalage change pendant le Ramadan.
- Un créneau commence strictement avant sa fin. Deux réservations ACTIVE se chevauchent si `existing.startAt < requested.endAt` ET `existing.endAt > requested.startAt`. Deux créneaux adjacents sont autorisés. Une réservation CANCELLED ne bloque plus la salle.

## Room

```json
{ "id": 1, "name": "Salle A101", "capacity": 30, "location": "Bâtiment A, 1er étage", "active": true }
```

`name` est unique, `capacity` est un entier supérieur ou égal à 1. Une salle inactive n'apparaît dans aucun résultat.

## Endpoints

| Méthode | Chemin | Rôle | Succès | Erreurs |
|---|---|---|---|---|
| GET | `/api/rooms?name=&minCapacity=` | authentifié | 200, liste de Room actives triées par nom | 400 (`minCapacity` < 1 ou non numérique), 401 |
| GET | `/api/rooms/available?startAt=&endAt=` | authentifié | 200, liste de Room actives libres sur la période | 400 (paramètre absent ou mal formé, `startAt` >= `endAt`), 401 |
| POST | `/api/reservations` | authentifié | 201, Reservation | 400, 401, 404 (salle inconnue ou inactive), 409 (chevauchement) |
| GET | `/api/reservations/mine` | authentifié | 200, ses réservations | 401 |
| POST | `/api/reservations/{id}/cancel` | propriétaire | 200, Reservation avec `status` CANCELLED | 401, 403 (pas le propriétaire), 404, 409 (déjà annulée) |

## Reservation

```json
{ "id": 7, "roomId": 1, "startAt": "2026-10-22T09:00:00+01:00", "endAt": "2026-10-22T11:00:00+01:00", "status": "ACTIVE" }
```

Corps de création : `{ "roomId": 1, "startAt": "...", "endAt": "..." }`. `userId` est calculé côté serveur.

## Format d'erreur commun

```json
{ "error": "Bad Request", "message": "startAt doit être strictement avant endAt" }
```

Même forme que `CustomBasicAuthEntryPoint` (401 : `{ "error": "Unauthorized", "message": "Authentication required" }`). Les erreurs métier sont renvoyées par un `@RestControllerAdvice` et non via `/error`, que `anyRequest().denyAll()` bloquerait.

## Concurrence

La création vérifie le chevauchement et enregistre dans **une seule transaction**, avec un verrou pessimiste (`PESSIMISTIC_WRITE`) sur la ligne de la salle. Deux requêtes simultanées sur la même salle sont sérialisées et la seconde reçoit 409. Un test à deux threads est obligatoire.

## Ordre des PR

1. Room et catalogue (`GET /api/rooms`) : SC-11, PR 1.
2. Reservation (création, `mine`, annulation) : SC-13 et SC-14.
3. Disponibilité intégrée (`/api/rooms/available`) : SC-11, PR 2.

## Hors périmètre

CRUD administrateur des salles, annulation par un administrateur, notifications, récurrence.
