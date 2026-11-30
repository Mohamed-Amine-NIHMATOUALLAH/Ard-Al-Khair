# ADR-010 — Inscription et activation des agriculteurs

## Contexte

La règle historique exigeait l’approbation administrative pour chaque compte. La V1 approuvée réserve cette étape aux parcours privilégiés qui l’exigent.

## Décision

L’identité publique et son email sont gérés par Keycloak. Access Service traite un jeton dont la signature, l’issuer et l’audience ont été vérifiés. Il exige le client OAuth ard-frontend, extrait iss et sub et retient email_verified uniquement en valeur booléenne vraie. Avant d'activer, le backend appelle le point UserInfo configuré et compare sub, email et email_verified. Une divergence ou un refus du jeton laisse le compte sans activation. Une indisponibilité renvoie HTTP 503. Le backend fixe AGRICULTEUR. PostgreSQL gère l’unicité du compte et une mise à jour conditionnelle permet l’activation des seuls agriculteurs en attente. La création et l’activation sont auditées avec leur mutation SQL. Les autres statuts restent inchangés lors du rejeu.

## Alternatives

Conserver une approbation manuelle pour chaque agriculteur, ou exposer des identifiants au backend. La première ne suit pas la V1. La seconde dupliquerait la responsabilité de Keycloak.

## Conséquences et exploitation

Le JSON du realm neuf autorise l’inscription, la vérification email et la récupération native. Pour un realm existant, appliquer ces réglages dans l’administration Keycloak et renseigner un SMTP sécurisé. L’import au démarrage ne remplace pas un realm existant. Vérifier l’émission de la claim email_verified via le scope email du client. Le navigateur futur rappelle POST /api/v1/accounts/register après réception d’un access token. La base matérialise alors EN_ATTENTE, puis ACTIF lorsque la preuve existe. Si Keycloak exige la vérification avant toute émission, le premier appel au backend intervient après celle-ci. Un compte PostgreSQL observable avant la validation du lien nécessiterait une notification authentifiée en amont. Cette modification reste ouverte.

## Risques et statut

Décision V1 approuvée. Vérifier le parcours de messagerie, la synchronisation du realm existant, la claim réelle et la concurrence PostgreSQL. Le changement dédié de l’email devra passer par Keycloak et synchroniser les informations vérifiées sans réactiver les comptes désactivés.

[Administration Keycloak](https://www.keycloak.org/docs/latest/server_admin/) · [Import de realm](https://www.keycloak.org/server/importExport)
