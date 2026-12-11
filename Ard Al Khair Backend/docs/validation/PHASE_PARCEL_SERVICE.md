# Validation — Parcel Service

## Périmètre implémenté

- CRUD `/api/v1/parcels` avec DTO validés et réponses Problem Details.
- Propriété des données liée au `sub` du JWT validé (signature RS256, émetteur, audience `ard-parcel-service`, expiration).
- Conflits de version renvoyés en HTTP 409; parcelles absentes ou appartenant à un autre utilisateur renvoyées en 404.
- PostgreSQL isolé (`ard_parcel_db` / `ard_parcel_user`), migration Flyway V1 et vérification Hibernate `validate`.
- Profils `local`, `docker`, contrat OpenAPI, image non-root et lancement Compose profil `parcel`.
- Tests unitaires, règles ArchUnit et test d'intégration HTTP/PostgreSQL Testcontainers ajoutés.

## Vérifications de cette session

| Commande | Résultat |
|---|---|
| `git diff --check` | Réussi |
| `docker compose --profile parcel config --quiet` depuis la racine avec variables exemple | Réussi |
| Validation JSON du realm Keycloak | Réussie |
| `mvn -B -ntp -Dmaven.repo.local=/tmp/ard-al-khair-m2 -pl services/parcel-service -am verify` | Bloqué avant compilation : Maven Central injoignable (`Unknown host repo.maven.apache.org`) et parent Spring Boot 4.2.0 absent du cache temporaire |

Les tests et le démarrage du conteneur restent à exécuter sur un environnement Java 21 avec dépendances Maven disponibles et moteur Docker. Aucune réussite de test Maven n'est revendiquée.

## Démarrage

Depuis la racine du dépôt, configurer `Ard Al Khair Backend/.env`, puis lancer `docker compose --profile parcel up --build --wait`. Sur un volume PostgreSQL déjà initialisé, créer d'abord `ard_parcel_user` et `ard_parcel_db` manuellement : les scripts `/docker-entrypoint-initdb.d` ne sont exécutés que lors de la création d'un volume vide.
