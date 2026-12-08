# ARD AL KHAIR — Stack technique

## Versions de référence (vérifiées au 7 décembre 2026)
| Outil / Framework | Version |
|---|---|
| Java (Microsoft OpenJDK) | 21.0.11 |
| JAVA_HOME | `$env:USERPROFILE\.jdks\ms-21.0.11` |
| Maven Wrapper | 3.10.2 |
| Spring Boot | 4.2.0 |
| Spring Cloud BOM | 2026.0.0 |
| Spring Cloud Config | 5.1.0 |
| Spring Cloud Netflix Eureka | 5.1.0 |
| Spring Cloud Gateway | 5.1.0 |
| Spring Cloud LoadBalancer | 5.1.0 |
| PostgreSQL | 17.12 (image Docker) |
| Keycloak | 26.8.2 (image Docker) |
| Docker Engine | 29.1.2 |
| Angular | 19.x (frontend) |
| JUnit 5 / Mockito | 5.24.0 |
| JaCoCo | 0.8.16 |
| ArchUnit | 1.5.1 |

## Conventions de configuration
- Variables d'environnement en MAJUSCULES pour les secrets : `CONFIG_SERVER_PASSWORD`, `EUREKA_PASSWORD`, `ACCESS_DB_PASSWORD`, etc.
- Propriétés Spring en minuscules avec tirets : `spring.cloud.config.username`.
- Profils actifs Docker : `SPRING_PROFILES_ACTIVE=docker` pour Access Service, `dev,native` pour Config Server.
- Le vérificateur de compatibilité Spring Cloud (`spring-cloud-starter-compatibility-verifier`) reste actif.

## Terminal et OS
- Système : Windows 11.
- Shell : Windows PowerShell 5.1 (pas de `&&` comme séparateur — utiliser `;` ou des appels séparés).
- Commandes Maven : toujours via `.\mvnw.cmd` depuis la racine backend.
- `JAVA_HOME` doit être positionné avant chaque invocation Maven dans les scripts.

## Base de données
- PostgreSQL 17 avec bases séparées par service.
- `ard_access_db` pour Access Service, `keycloak_db` pour Keycloak.
- Script d'initialisation : `infrastructure/postgres/10-create-databases.sh`.
- Flyway gère les migrations. Les migrations appliquées sont immuables.

## Keycloak
- Démarrage en mode `start-dev` avec import du realm `ard-al-khair-realm.json`.
- Port hôte 9090 → port conteneur 8080.
- Healthcheck via le port de management 9000 (`/health/ready`).
