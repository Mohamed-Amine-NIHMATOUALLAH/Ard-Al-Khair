# ARD AL KHAIR — Sécurité

## Règles absolues
- Aucun secret en dur dans le code (mots de passe, secrets clients, tokens, clés).
- Aucun JWT, mot de passe ou secret client dans les logs ni dans les rapports de validation.
- Aucun CORS universel avec credentials (`allowedOrigins: "*"` interdit).
- Aucune désactivation de la validation JWT pour contourner un problème réseau Docker.
- Aucun `direct_access_grants` ou désactivation MFA pour simplifier les tests.
- Ne pas modifier les migrations Flyway déjà appliquées.
- Ne jamais réutiliser un ancien rapport de validation pour déclarer une nouvelle réussite.

## Config Server
- HTTP Basic avec BCrypt. Credentials via `CONFIG_SERVER_USERNAME` / `CONFIG_SERVER_PASSWORD`.
- Seul le rôle `CONFIG_CLIENT` peut lire les configurations (`/[app]/[profiles]`).
- Les endpoints `/actuator/**` (sauf `/health`), `/internal-config/**`, `/encrypt/**`, `/decrypt/**` sont tous refusés.
- Seules trois propriétés publiques distribuées : `server.shutdown`, `spring.lifecycle.timeout-per-shutdown-phase`, `logging.level.ma.ardalkhair`.
- `/actuator/health` est accessible anonymement pour les sondes.

## Discovery Server (Eureka)
- HTTP Basic avec rôle `DISCOVERY`. Credentials via `EUREKA_USERNAME` / `EUREKA_PASSWORD`.
- `/eureka/peerreplication/**` refusé.
- Dashboard (`/`) accessible uniquement avec authentification (GET uniquement).
- `/actuator/env` refusé même avec authentification.
- Liveness et Readiness exposés en lecture anonyme pour les healthchecks Docker.

## API Gateway
- OAuth2 Resource Server, validation JWT RS256 (JWKS via Keycloak).
- Validations obligatoires : signature, issuer, audience (`ard-access-service`), expiration, présence de `exp`.
- CORS explicite : origines listées dans `GATEWAY_CORS_ALLOWED_ORIGINS`. Pas de wildcard.
- En-tête `X-Correlation-ID` : validé et sanitisé (pattern `[A-Za-z0-9_-]{1,64}`).
- Bearer token transmis à Access Service ; Access Service vérifie le statut du compte à chaque requête.
- Politique de refus par défaut : `anyExchange().denyAll()`.
- `/actuator/**`, `/eureka/**`, `/internal/**`, `/v3/api-docs/**`, `/swagger-ui/**` : tous refusés.
- Rate limit global (token bucket) configurable via `GATEWAY_REQUESTS_PER_SECOND`.

## Access Service
- OAuth2 Resource Server indépendant. Vérifie le statut du compte à chaque requête.
- Un compte bloqué ou désactivé est rejeté même si le JWT est encore valide techniquement.
- Profil `spring-cloud` Maven pour ajouter Config Client et Eureka Client sans modifier la baseline.

## Git et secrets
- `.env` contient les secrets locaux. Ne jamais afficher son contenu intégral ni le committer.
- `.gitignore` et `.dockerignore` excluent les caches, `target`, `node_modules`, etc.
- Aucun commit, tag ou push sans autorisation explicite.
- Le tag `access-service-v1.0.0` au commit `2ce67fb` ne doit jamais être déplacé, supprimé ou recréé.
