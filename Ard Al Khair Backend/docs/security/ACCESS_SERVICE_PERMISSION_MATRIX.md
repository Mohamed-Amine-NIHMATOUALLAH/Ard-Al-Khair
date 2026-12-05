# Matrice des autorisations Access Service

| Opération | Identité et portée | État | HTTP |
|---|---|---|---|
| Inscription agriculteur | JWT valide émis pour `ard-frontend`, sujet courant, requête sans corps | Activation si agriculteur en attente et email attesté par Keycloak, sinon état courant | 200, 400, 401, 403 |
| Modifier son profil | JWT de ard-frontend, sujet courant, version reçue du serveur | ACTIF | 200, 400, 401, 403, 409 |
| Préparer le changement d’email | Sujet courant, authentification récente, identifiant de corrélation côté serveur | ACTIF | 200, 401, 403 |
| Consulter la liste des comptes | ADMINISTRATEUR et ACCOUNT_LIST, ACR MFA dédié, rôle et statut actuels en base | ACTIF | 200, 400, 401, 403 |
| Consulter un compte | ADMINISTRATEUR et ACCOUNT_READ, ACR MFA dédié, rôle et statut actuels en base | ACTIF | 200, 400, 401, 403, 404 |
| Lire rôles et permissions | ROLE_READ ou PERMISSION_READ selon la route, ACR MFA dédié, rôle et statut actuels en base | ACTIF | 200, 401, 403 |
| Confirmer le nouvel email | Sujet courant, authentification récente, preuve UserInfo, corrélation et version | ACTIF | 200, 400, 401, 403, 409, 503 |
| Consulter son statut | JWT valide émis pour `ard-frontend`, sujet courant | Tous les états, donnée limitée au statut | 200, 401, 403, 404 |
| Consulter son profil | JWT valide émis pour `ard-frontend`, sujet courant | ACTIF | 200, 401, 403 |
| Actuator Prometheus | JWT valide avec scope technique metrics | Hors comptes métier | 200, 401, 403 |
| Administration, droits, sessions | Catalogue et conditions de la spécification complémentaire | A VALIDER | A VALIDER |

Les rôles métier dans un JWT ne donnent aucun accès supplémentaire aux API implémentées. Chaque ressource personnelle est rattachée au sujet vérifié côté serveur.
# Mise à jour de clôture Windows — 5 décembre 2026

Le client technique `ard-access-service` utilise `query-users`, `view-users`, `manage-users`, `view-realm`, le scope `kc-admin-api` et les audiences Admin API nécessaires. Aucun `realm-admin`, `manage-realm`, `manage-clients` ou `impersonation` n'est attribué. Les mutations de comptes, les trois rôles métier et les sessions ont été exercés sur des comptes de test dédiés; les preuves XML sont archivées dans `docs/validation/evidence/final-20261205-194849`.
