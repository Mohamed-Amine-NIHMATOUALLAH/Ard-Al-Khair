# Sensor Service

Service de gestion des capteurs et des mesures de l'utilisateur authentifié.

API v1 : `POST/GET /api/v1/sensors`, `GET/PUT/DELETE /api/v1/sensors/{id}`, `POST/GET /api/v1/sensors/{id}/measurements`.

Chaque capteur appartient au `sub` du JWT Keycloak. Les mesures ne sont accessibles qu'au propriétaire du capteur. PostgreSQL et Flyway sont isolés dans `ard_sensor_db` avec le rôle `ard_sensor_user`. L'image Docker exécute Java sous l'UID non privilégié `10001`.

Lancement : `docker compose --profile sensor up --build --wait` depuis le dossier backend, après configuration de `SENSOR_DB_PASSWORD`.
