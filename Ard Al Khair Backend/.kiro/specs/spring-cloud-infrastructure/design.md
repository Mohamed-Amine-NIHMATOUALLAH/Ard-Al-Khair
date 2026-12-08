# Spring Cloud Infrastructure V1.0.0 — Conception technique

## Config Server

### Backend de configuration
Backend natif (`spring.cloud.config.server.native`) avec les fichiers de configuration dans `classpath:/configuration/`.
Pas de dépôt Git supplémentaire en développement local — les fichiers sont embarqués dans le JAR.
En production (`prod` profile) : backend Git via `CONFIG_SERVER_GIT_URI`.

### Propriétés distribuées (liste blanche)
Seules trois propriétés sont autorisées par `PublishedConfiguration` :
- `server.shutdown` → pattern `graceful|immediate`
- `spring.lifecycle.timeout-per-shutdown-phase` → pattern `[1-9][0-9]?s`
- `logging.level.ma.ardalkhair` → pattern `INFO|WARN|ERROR`

Toute autre propriété (secrets, URLs, paths) est silencieusement exclue.

### Sécurité
`ConfigServerSecurity` : HTTP Basic stateless, `InMemoryUserDetailsManager`, BCrypt.
Credentials : `ardalkhair.config-client.username` / `ardalkhair.config-client.password` (injectés depuis l'environnement).

### Profils
- Dev/test : `native` (fichiers classpath).
- Prod : `git` (URI externe).
- Préfixe `/internal-config` refusé par la sécurité.
- Route publique exposée : `/{application}/{profiles}` et `/{application}/{profiles}/{label}`.

## Discovery Server

### Configuration standalone
```yaml
eureka.client.register-with-eureka: false
eureka.client.fetch-registry: false
eureka.server.wait-time-in-ms-when-sync-empty: 0
```

### Healthcheck personnalisé
`RegistryReadiness` écoute `EurekaServerStartedEvent` et passe `DOWN` → `UP` une fois le serveur Eureka initialisé.
Ajouté au groupe `readiness` pour les probes Docker.

### Sécurité
`DiscoverySecurity` : HTTP Basic stateless, rôle `DISCOVERY`.
CSRF désactivé pour `/eureka/**` (clients REST sans session).
Peer replication refusée (standalone, pas de cluster).

## API Gateway

### Routes Access Service
5 groupes de routes définis dans `AccessRoutes` via `RouteLocatorBuilder` :
- Queries (GET) : accounts list/detail, me, me/status, me/sessions, roles, permissions.
- Registration (POST) : registration, register.
- Mutations (POST) : advisors, administrators, state changes, roles, email change.
- Profile (PATCH) : me.
- Deletions (DELETE) : roles, sessions.

Toutes les routes pointent vers `lb://access-service`.
La découverte automatique Eureka est désactivée (`discovery.locator.enabled: false`).

### Sécurité OAuth2
`GatewaySecurity` construit un `NimbusReactiveJwtDecoder` avec 4 validateurs :
- `JwtTimestampValidator(Duration.ZERO)` — expiration stricte.
- `JwtIssuerValidator` — issuer exact.
- `JwtAudienceValidator` — audience `ard-access-service`.
- `JwtClaimValidator<Instant>(exp, ...)` — présence obligatoire de `exp`.

Issuer public : `http://localhost:9090/realms/ard-al-khair`.
JWKS : `http://keycloak:8080/realms/ard-al-khair/protocol/openid-connect/certs` (interne Docker).

### Filtres
- `CorrelationFilter` (priorité HIGHEST) : sanitise et propage `X-Correlation-ID`.
- `AccessRequestFilter` (ordre -2) : rate limit token bucket thread-safe, retourne 429 + `Retry-After: 1`.

### Gestion des erreurs
- 503 : aucune instance disponible (LoadBalancer).
- 504 : timeout response (`GATEWAY_RESPONSE_TIMEOUT`).
- 502 : connexion brisée côté aval (`IOException` → `ResponseStatusException(502)`).
- 404 : route non définie (retourné par Spring Gateway).

## Docker Compose

### compose.yml
Profils : `cloud` pour Config Server, Discovery Server, API Gateway.
Profil `access` pour Access Service sans Spring Cloud.
Réseau commun `backend`.

### compose.cloud.yml
Surcharge Access Service pour le profil `cloud` : ajoute `spring-cloud` Maven profile, profils `docker,cloud`, Config Client et Eureka Client.

### Variables d'environnement requises pour le stack Cloud
- `CONFIG_SERVER_USERNAME` / `CONFIG_SERVER_PASSWORD`
- `EUREKA_USERNAME` / `EUREKA_PASSWORD`
- `KEYCLOAK_ISSUER_URI` / `KEYCLOAK_JWK_SET_URI`
- `GATEWAY_CORS_ALLOWED_ORIGINS`

## Healthchecks Docker
| Service | Endpoint | Outil |
|---|---|---|
| PostgreSQL | `psql -c "SELECT count(*)"` | bash |
| Keycloak | `/health/ready` (port 9000) | bash/TCP |
| Access Service | `/actuator/health` | wget |
| Config Server | `/actuator/health` | wget |
| Discovery Server | `/actuator/health/readiness` | wget |
| API Gateway | `/actuator/health` | wget |
