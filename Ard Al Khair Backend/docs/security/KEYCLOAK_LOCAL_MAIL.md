# Realm existant et SMTP de développement

## Réglages à appliquer sans réimport complet

Dans la console Keycloak, sélectionner le realm ard-al-khair. Activer User registration, Verify email et Forgot password. Désactiver Duplicate emails. Vérifier les réglages avant et après chaque changement. Une seconde exécution doit laisser ces mêmes valeurs. Préserver les clients, leurs URLs, les rôles existants et les paramètres des autres realms. Le JSON d’import s’applique uniquement à un realm neuf.

Pour ard-frontend, conserver le code flow et PKCE S256, avec openid et le scope email. Vérifier que les mappers email et email_verified sont disponibles dans l’access token et dans UserInfo. Ne pas affecter un rôle privilégié dans les rôles par défaut du realm. Access Service fixe AGRICULTEUR dans PostgreSQL.

## Courrier local uniquement

Depuis le backend, démarrer Mailpit avec :

```powershell
docker compose --profile mail-test up -d --wait mailpit
```

Dans les paramètres Email de ce realm de développement, utiliser l’hôte mailpit, le port 1025 et une adresse expéditrice de test telle que noreply@ard.example.test. Désactiver SSL, STARTTLS et l’authentification pour ce seul SMTP interne de développement. Vérifier que la boîte est accessible depuis http://127.0.0.1:8025. Le profil ne publie aucun port SMTP et ne configure aucun relais ni SMTP de production.

Utiliser uniquement des identités dédiées sous example.test. Exécuter les opérations de vérification d'email, invitation conseiller, invitation administrateur, réinitialisation et changement d'email lorsqu'elles sont disponibles. Vérifier la réception et l'usage de chaque lien sans copier les liens ou jetons dans des journaux. Pour changer d’email, vérifier l’activation de l’action requise UPDATE_EMAIL et de la confirmation avant modification. Le POST de préparation renvoie UPDATE_EMAIL au client actif récemment authentifié. Le client devra utiliser un nouveau parcours Authorization Code avec PKCE, kc_action=UPDATE_EMAIL et max_age=300, puis vérifier le retour de Keycloak. La synchronisation du changement reste à implémenter. Ne pas utiliser une lecture UserInfo ponctuelle comme preuve d’atomicité. Une future réconciliation doit relire la source Keycloak, traiter les événements dans un ordre monotone et converger après erreur sans restaurer un email obsolète.

Une fois le realm associé à Mailpit, lancer Validate-AccessService.ps1 avec -VerifierSmtpLocal et -VerifierJwtKeycloak pour les sondes. Refaire ensuite la première synchronisation avec un ancien JWT après un changement d’adresse, sur un compte de test encore en attente. Le compte ne doit pas être activé par cet ancien jeton. Terminer avec un JWT qui porte l’adresse actuelle confirmée.

Pour la production, mettre en place un fournisseur distinct avec transport authentifié, secrets protégés et politique de délivrabilité approuvée.

[Dockerfile Mailpit 1.34.0](https://github.com/axllent/mailpit/blob/v1.34.0/Dockerfile) · [Administration Keycloak](https://www.keycloak.org/docs/latest/server_admin/)
