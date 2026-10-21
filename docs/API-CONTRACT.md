# Contrat partagé — version de préparation

Les éléments « à créer » sont des conventions pour travailler en parallèle, pas des fonctionnalités déjà livrées. Conserver ces conventions ou convenir ensemble d'un changement avant de modifier les deux côtés de l'API.

## Authentification retenue

- Comptes de démonstration locaux : `admin@smartcompus.com`, `professeur@smartcompus.com`, `etudiant@smartcompus.com` ; mot de passe `1234` (profil `dev`). Le formulaire demande un e-mail.
- POST /api/auth/login : corps {"email":"...","password":"..."} ; succès {"token":"...","email":"...","authorities":[{"authority":"ROLE_ETUDIANT"}]}.
- POST /api/auth/verifier_token : en-tête Authorization: Bearer <token> ; vérification conservée depuis le code source.
- Rôles : ADMIN, PROFESSEUR, ETUDIANT. Mapping interface : admin, professor, student.
- Les requêtes protégées utilisent le token. Le serveur déduit l'utilisateur du principal authentifié ; le client ne choisit pas l'identité de l'auteur d'une réservation.
- Les erreurs normalisées et le suivi de trois échecs restent à finaliser dans SC-5/SC-10. Une déconnexion locale ne constitue pas une révocation serveur du JWT.

## Salles — contrat préparatoire

Le détail (endpoints, rôles, erreurs, concurrence, ordre des PR) est dans `docs/contrat-room-reservation.md` (SC-32).

Modèle Room : id (Long), name, capacity (entier positif), location, active.

- GET /api/rooms : catalogue, filtres name et minCapacity.
- GET /api/rooms/available?startAt=...&endAt=... : disponibilité sur une période ; intégration avec le module réservation à coordonner.
- La saisie/donnée de démonstration des salles est une tâche technique du module, sans introduire obligatoirement un CRUD administratif complet.

## Réservations — contrat préparatoire

Modèle Reservation : id, roomId, userId (déduit du serveur), startAt, endAt, status (ACTIVE ou CANCELLED).

- POST /api/reservations : corps {roomId, startAt, endAt}.
- GET /api/reservations/mine : réservations de l'utilisateur authentifié.
- POST /api/reservations/{id}/cancel : annulation par le propriétaire.

Dates : ISO 8601 avec décalage explicite ; échanger en instants cohérents et afficher dans le fuseau Africa/Casablanca. Début strictement avant fin. Deux réservations actives se chevauchent si existing.startAt < requested.endAt ET existing.endAt > requested.startAt. Deux créneaux adjacents sont permis.

La création doit rester correcte pour deux requêtes simultanées sur la même salle : convenir du mécanisme transactionnel et écrire un test. Les réservations annulées ne bloquent plus la disponibilité. Un client ne peut pas annuler une réservation appartenant à un autre utilisateur.

## Vérifications et réponses proposées

400 pour données invalides, 401 pour absence/échec d'authentification, 403 pour droits insuffisants, 404 pour ressource introuvable, 409 pour conflit de réservation. S'accorder sur un JSON d'erreur commun avant l'intégration des écrans.
