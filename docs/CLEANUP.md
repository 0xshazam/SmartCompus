# Nettoyage effectué

Retenu : composants utiles de connexion/JWT/utilisateur/rôles, formulaire React adapté, wrappers Maven et configuration minimale.

Retiré du livrable : QCM/exercices/annonces/réunions, intégrations Zoom/Supabase/mail/cloud/Django, environnement Python et base SQLite, packages inutilisés, anciennes clés de service, données/rapports/médias personnels, dépendances installées et résultats de build.

Adapté : séparation backend/frontend ; nom/package SmartCampus ; modèle utilisateur limité aux données et rôles utiles ; suppression des références aux entités retirées ; origine/API configurables ; suppression de l'impression d'un hash de mot de passe au démarrage ; déconnexion locale qui efface les valeurs d'authentification.

Ajout du 19 octobre 2026 : MySQL via `docker-compose.yml`, configuration locale par `.env`, initialisation des rôles et de trois comptes de démonstration dans `config/DataInitializer.java`, tests d’initialisation et vérification de connexion API avec MySQL. Voir `VALIDATION.md`.

Restent hors de ce changement : suivi de trois échecs, suite métier complète de connexion/déconnexion, Jenkins opérationnel, dépôt distant du groupe, salles et réservations.
