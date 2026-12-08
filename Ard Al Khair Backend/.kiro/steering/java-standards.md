# ARD AL KHAIR — Standards Java

## Principes appliqués
- SOLID, KISS, DRY, YAGNI.
- Injection par constructeur (pas de `@Autowired` sur champ).
- Configuration typée et validée (`@ConfigurationProperties` avec `@Validated`).
- Nommage cohérent : classes en PascalCase, méthodes en camelCase, constantes en UPPER_SNAKE_CASE.
- Encapsulation : visibilité minimale, classes package-private par défaut dans les modules techniques.
- Immutabilité : `record` pour les DTOs et les valeurs, `final` sur les champs injectés.
- Gestion explicite des erreurs : pas de catch vide, pas d'exception avalée silencieusement.
- Pas de secrets en dur.
- Pas de dépendances inutiles.
- Pas de code mort.
- Pas de TODO bloquants.

## Architecture hexagonale (services métier uniquement)
Packages : `domain`, `application`, `infrastructure`.
- `domain` : entités, règles métier, ports (interfaces). Aucune dépendance vers Spring.
- `application` : cas d'utilisation, orchestration. Dépend uniquement de `domain`.
- `infrastructure` : adaptateurs (JPA, REST, Keycloak, Flyway). Dépend de `application` et `domain`.

Les composants techniques (Config Server, Discovery Server, API Gateway) n'appliquent pas cette couche — leur structure plate est suffisante.

## Composants techniques Spring Cloud
Toutes les classes de configuration sont `@Configuration(proxyBeanMethods = false)`.
Aucune base de données, aucune couche métier dans Config Server, Discovery Server ou API Gateway.
La sécurité est configurée par `SecurityFilterChain` / `SecurityWebFilterChain` (pas de `WebSecurityConfigurerAdapter`).

## Java 21
Utiliser les records, text blocks, sealed classes et pattern matching lorsqu'ils améliorent la lisibilité.
Utiliser les virtual threads uniquement avec justification (déjà utilisés dans le serveur test de GatewayHttpTest).

## Observabilité
- Spring Boot Actuator activé sur tous les services.
- `/actuator/health` exposé publiquement.
- Liveness et Readiness probes sur Discovery Server et Access Service.
- `X-Correlation-ID` propagé par Gateway et transmis aux services en aval.
- Logs en UTC (`-Duser.timezone=UTC`).
- Pas de JWT, mot de passe ou secret dans les logs.
