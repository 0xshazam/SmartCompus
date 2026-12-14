# Vérifier SmartCampus

Les commandes de lancement et les comptes de démonstration figurent dans le [README](../README.md).

## Tests automatisés

- Dans `backend/`, lancer `.\mvnw.cmd -B clean verify`. Les tests utilisent H2 et couvrent l’initialisation, la santé, les connexions, les droits, le catalogue, les réservations concurrentes et les décisions.
- Dans `frontend/`, lancer `npm ci`, `npm test` et `npm run build`. Les tests vérifient la conversion des heures, les créneaux invalides et les actions permises selon le statut.

## Contrôle manuel sur MySQL

1. Vérifier qu’un troisième échec de connexion affiche une aide. Le compteur concerne le formulaire courant et ne bloque pas le compte.
2. Dans deux onglets distincts, suivre le [parcours de réservation](../README.md#tester-une-demande-de-réservation). Vérifier que seul l’administrateur voit les demandes des autres.
3. Pendant l’attente puis après approbation, chercher la même salle sur la même période. Elle doit être absente. Un créneau adjacent reste possible.
4. Annuler avant le début, réserver à nouveau avec le compte professeur, puis refuser la demande. Vérifier la disponibilité et l’historique après chaque action.
5. Se déconnecter dans un onglet et actualiser une page protégée. Seul cet onglet doit revenir à la connexion.

## Mise à jour

Avec le profil `dev`, Hibernate adapte la colonne MySQL `reservations.status` en `VARCHAR(20)` au démarrage. Conserver le volume et utiliser le frontend et le backend de la même version. L’ancien backend ne sait pas lire les nouvelles valeurs `PENDING` et `REJECTED`.
