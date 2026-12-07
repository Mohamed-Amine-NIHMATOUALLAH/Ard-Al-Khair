# ARD AL KHAIR Backend

Projet Maven multi-modules Java 21. Les modules `services/access-service` et `services/parcel-service` utilisent Spring Boot 4.2.0. L'[architecture cible](docs/architecture/architecture.md), les [ADR](docs/adr/) et les rapports de validation documentent les phases.

## Démarrage local sous PowerShell

Depuis le dossier backend, avec un JDK 21 et un moteur Docker Linux accessibles :

```powershell
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\ms-21.0.11"
if (!(Test-Path -LiteralPath .env)) { Copy-Item .env.example .env }
notepad .env
Get-NetTCPConnection -State Listen -ErrorAction SilentlyContinue |
    Where-Object LocalPort -in 5432,8081,9090
docker compose --profile access config --quiet
docker compose --profile access up --build --wait
Invoke-RestMethod http://127.0.0.1:8081/actuator/health
(Invoke-WebRequest -SkipHttpErrorCheck http://127.0.0.1:8081/api/v1/accounts).StatusCode
```

Renseigner les six variables obligatoires non vides dans `.env`, avec des secrets distincts. Créer ce fichier seulement s'il n'existe pas déjà. Le test de santé doit renvoyer `UP` et la requête métier anonyme doit renvoyer `401`. La console Keycloak est accessible à `http://localhost:9090`. Swagger UI est accessible à `http://127.0.0.1:8081/swagger-ui.html`.

Pour lancer Access Service sur la machine, démarrer `docker compose up -d --wait postgres keycloak`, définir `ACCESS_DB_PASSWORD` dans l'environnement PowerShell, puis exécuter `./mvnw.cmd -pl services/access-service spring-boot:run '-Dspring-boot.run.profiles=local'`. La commande `./mvnw.cmd verify` exécute aussi l'intégration PostgreSQL isolée. Les profils `local` et `docker` sont dédiés au développement. En production, fournir `ACCESS_DB_URL`, `ACCESS_DB_USER`, `ACCESS_DB_PASSWORD`, `ACCESS_OIDC_ISSUER` et `ACCESS_OIDC_JWKS`, avec TLS et une configuration Keycloak de production.

Pour lancer Parcel Service, suivre [son guide](services/parcel-service/README.md). Le rapport [PHASE_PARCEL_SERVICE](docs/validation/PHASE_PARCEL_SERVICE.md) distingue les contrôles exécutés des tests encore bloqués par l'accès à Maven Central.

Pour lancer Sensor Service, suivre [son guide](services/sensor-service/README.md) et utiliser le profil Compose `sensor`.

PostgreSQL crée les bases et rôles au premier démarrage d'un volume vide. Keycloak importe le realm à sa création. Sur un volume déjà initialisé, modifier les rôles, secrets et clients par les procédures d'administration. La rotation des variables dans `.env` ne modifie pas les secrets existants. `docker compose --profile access down` conserve le volume.
