# Vérifications — 19 octobre 2026

- Configuration locale : `docker-compose.yml`, MySQL officiel `8.4.11`, port `127.0.0.1:3307`, volume nommé dans `/var/lib/mysql`, profil Spring `dev`.
- Configuration frontend : `npm run dev`, port 3000 strict dans `frontend/vite.config.js` ; CORS backend aligné sur `http://localhost:3000`.
- Comptes actuels : `admin@smartcompus.com`, `professeur@smartcompus.com`, `etudiant@smartcompus.com` ; mot de passe de démonstration `1234`, stocké en BCrypt. Ces valeurs concernent uniquement le profil local `dev`.
- Backend : `mvn -B verify` réussi ; quatre tests H2 exécutés, aucun échec ni test ignoré. Ils couvrent les comptes/rôles, BCrypt, la préservation des comptes existants, la reprise des comptes manquants, le refus d’un mot de passe initial vide et la désactivation hors développement.
- Environnement backend : Maven 3.9.9, JDK 23.0.2 avec compilation ciblant Java 17. Aucun contrôle sur un runtime JDK 17 dans cette vérification.
- Docker Desktop a été redémarré pour ce contrôle. Le volume courant était neuf et sans tables ; le backend a créé le schéma puis trois rôles, trois utilisateurs et trois associations.
- API vérifiée contre MySQL avec un backend temporaire sur le port 8082 : connexions et validation JWT réussies pour les trois comptes (HTTP 200), refus du mauvais mot de passe et d’un JWT invalide (HTTP 401), prérequête CORS acceptée depuis le port 3000.
- Trois mauvais mots de passe successifs pour le professeur : même réponse générique HTTP 401 à chaque tentative ; connexion avec le bon mot de passe toujours possible ensuite. Aucun compteur ni message spécifique après trois tentatives n’est implémenté. SC-10 reste ouvert.
- Frontend : `npm run build` réussi (Node 22.16.0, Vite 6.3.3). Formulaire revenu à un champ e-mail.
- Déconnexion : code vérifié dans `App.jsx` ; suppression des clés `user`, `token`, `email`, remise à zéro de l’utilisateur et redirection des routes protégées vers la connexion. Aucun contrôle visuel navigateur effectué dans cette passe ; vérifier manuellement déconnexion et accès après rafraîchissement avant de clôturer SC-7.
- La dernière installation npm signalait 12 vulnérabilités des dépendances existantes (1 faible, 1 modérée, 10 élevées). Aucune mise à jour automatique majeure dans ce changement.

Les quatre tests d’initialisation ne constituent pas la suite métier complète SC-9. La vérification H2 est complétée par les appels API MySQL ci-dessus. Jenkins, les salles et les réservations ne sont pas validés ici. Le dossier local n’est pas encore un dépôt Git ; clôturer SC-18 après création du dépôt distant, premier push et vérification des conventions de contribution.

Les fichiers `.env` et les résultats de build sont ignorés par Git. Les traces détaillées restent dans l’espace de travail Codex, hors des sources du projet.
