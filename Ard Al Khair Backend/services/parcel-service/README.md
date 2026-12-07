# Parcel Service

Service de gestion des parcelles de l'agriculteur connecté. Chaque requête métier est limitée au `sub` du JWT Keycloak vérifié par Spring Security.

## API v1

- `POST /api/v1/parcels` : créer une parcelle.
- `GET /api/v1/parcels` : lister les parcelles du propriétaire connecté.
- `GET /api/v1/parcels/{id}` : consulter une parcelle.
- `PUT /api/v1/parcels/{id}` : modifier une parcelle avec sa `version`.
- `DELETE /api/v1/parcels/{id}` : supprimer une parcelle.

Les coordonnées latitude/longitude sont facultatives mais doivent être fournies ensemble. La superficie est exprimée en hectares. Les réponses d'erreur utilisent Problem Details RFC 9457.

Le client public Keycloak `ard-frontend` doit émettre l'audience `ard-parcel-service`. Le mapper correspondant est ajouté au realm fourni. Après modification, les realms déjà importés doivent être mis à jour dans Keycloak par l'administration; la mise à jour du fichier ne modifie pas un volume existant.

## Exécution locale

Depuis `Ard Al Khair Backend`, démarrer PostgreSQL et Keycloak avec `docker compose up -d --wait postgres keycloak`, exporter `PARCEL_DB_PASSWORD`, puis lancer `./mvnw -pl services/parcel-service spring-boot:run -Dspring-boot.run.profiles=local`. Swagger UI est disponible sur `http://127.0.0.1:8082/swagger-ui.html`.

La base `ard_parcel_db` et le rôle `ard_parcel_user` sont créés au premier démarrage du volume PostgreSQL à l'aide de `PARCEL_DB_PASSWORD`. Sur un volume existant, les scripts d'initialisation Docker ne sont pas rejoués : créer une fois le rôle et la base avec un compte PostgreSQL administrateur avant de lancer le service. Le healthcheck PostgreSQL continue de vérifier les deux bases historiques afin de ne pas rendre indisponible Access Service sur les anciens volumes.

## Docker Compose

Avec les variables du fichier `.env`, depuis le dossier backend :

```powershell
docker compose --profile parcel up --build --wait
```

La compilation du conteneur s'appuie sur Maven Wrapper et l'image exécute Java sous l'UID non privilégié `10001`.
