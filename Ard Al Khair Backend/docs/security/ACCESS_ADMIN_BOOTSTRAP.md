# Initialiser le premier administrateur métier en local

Procédure réservée à un opérateur autorisé disposant du moteur Docker de la pile locale. Elle promeut un compte métier agriculteur déjà actif. Préparer un compte nominatif et vérifié dans le realm ard-al-khair. Configurer dans Keycloak une valeur ACR dédiée reliée à un parcours qui impose réellement le MFA. Vérifier cette correspondance dans le realm. La console d’administration technique de Keycloak et le premier administrateur métier ont des responsabilités distinctes.

Après validation de Flyway V6, depuis le backend officiel :

```powershell
.\docs\validation\Initialize-FirstAccessAdministrator.ps1 -AcrMfaAttendu '<ACR-MFA-configure>'
```

Utiliser la valeur réellement configurée. Les lectures administratives utilisent ACCESS_ADMIN_MFA_ACR, dont la valeur par défaut est ard-admin-mfa. Si la valeur du realm diffère, définir la même valeur dans l’environnement d’Access Service et passer celle-ci au script. Le script affiche une confirmation d’opérateur et demande de saisir de manière masquée un access token récent pour le candidat, issu de ard-frontend. Utiliser un parcours Authorization Code avec PKCE et le niveau MFA requis. Le script exige que le JWT soit accepté par Access Service pour le compte actif et que UserInfo Keycloak confirme le sujet et le caractère vérifié de son email. Seuls la décision et l’identifiant de corrélation sont imprimés.

La fonction SQL de V6 est réservée au propriétaire de la fonction et aux rôles qui recevraient explicitement ce droit. L’API publique ne l’appelle pas. Elle sérialise l’initialisation avec la garde V5, refuse une promotion si un administrateur existe déjà, permet le rejeu de la même cible et journalise la première promotion. L’opérateur consigne l’identifiant de corrélation dans le ticket d’exploitation. Cette procédure vise l’état métier PostgreSQL. La projection du rôle vers Keycloak et une vérification continue de la disponibilité de cette identité restent à implémenter.

Pour la récupération, vérifier d’abord la cause dans le realm configuré, restaurer l’authentification du compte d’administration existant par une procédure contrôlée, puis refaire les sondes. Si l’identité a été supprimée ou si l’état local ne peut plus être restauré sans modifier les autorisations, arrêter la procédure initiale et faire approuver une récupération hors bande à deux opérateurs. La fonction de bootstrap ne contourne pas un administrateur préexistant, même inactif.

Le script de validation de la pile ne lance pas le bootstrap. Dans un environnement de test isolé, BootstrapFirstAdministratorIT vérifie un candidat en attente, deux promotions concurrentes, le rejeu et l’audit unique. Ne pas exécuter le test dans une base existante.

[Configuration des niveaux d’authentification dans Keycloak](https://www.keycloak.org/docs/latest/server_admin/#_step-up-flow)
