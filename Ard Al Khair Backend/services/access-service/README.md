# Access Service

Access Service associe les comptes métier aux identités Keycloak. Le contrat des comptes personnels couvre l’inscription d’un agriculteur en attente, la consultation de son statut et la lecture du profil actif. Prometheus requiert le scope `metrics`. Swagger et OpenAPI sont disponibles avec les profils `local` et `docker`.

Le domaine communique avec PostgreSQL via un port et un adaptateur JPA. Flyway V2 crée `access_account`. Le rôle d’inscription est fixé côté serveur et l’identité provient du JWT. Voir [architecture](../../docs/architecture/access-service.md), [règles métier](../../docs/business/ACCESS_SERVICE_BUSINESS_RULES.md) et [contrat OpenAPI](../../contracts/openapi/access-accounts-v1.yaml).

Depuis la racine Maven, `.\mvnw.cmd test` lance les tests hors Docker et `.\mvnw.cmd clean verify` lance aussi les tests PostgreSQL. Le [README backend](../../README.md) décrit la configuration des profils. Le [script de validation](../../docs/validation/Validate-AccessService.ps1) vérifie la pile locale depuis Windows PowerShell. Utiliser son option `-VerifierJwtKeycloak` avec un access token déjà émis pour `ard-frontend` par un parcours autorisé. Le script invite à le saisir de manière masquée.
