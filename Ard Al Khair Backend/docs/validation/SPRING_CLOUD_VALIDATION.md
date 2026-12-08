# Rapport de validation Spring Cloud — ARD AL KHAIR

**La validation intégrée reste bloquée par l’accès au moteur Docker.**

## Versions et résultats

Java Microsoft 21.0.11, Maven Wrapper 3.10.2, Spring Boot 4.2.0, Spring Security 7.2.0 et BOM Spring Cloud 2026.0.0. Config, Netflix Eureka et Gateway sont résolus en 5.1.0. Le vérificateur de compatibilité reste actif.

| Composant | Fonctions | Tests | Échecs | Erreurs | Ignorés | Lignes JaCoCo |
|---|---|---:|---:|---:|---:|---:|
| Config Server (8888) | Configuration native et Git, profils, HTTP Basic, filtrage des propriétés | 8 | 0 | 0 | 0 | 87,10 % (54/62) |
| Discovery Server (8761) | Registre Eureka, heartbeats, authentification, disponibilité | 4 | 0 | 0 | 0 | 93,10 % (27/29) |
| API Gateway (8080) | Routes Access v1, LoadBalancer, JWT, CORS, limites et délais | 17 | 0 | 0 | 0 | 95,18 % (79/83) |

Les suites couvrent les refus d’accès, le cycle de vie Eureka, les profils Config et la protection des propriétés, ainsi que les routes, le CORS, les JWT de test signés en RSA et les erreurs downstream de la passerelle. La couverture par lignes est mesurée sur le code des nouveaux modules.

Access Service a réussi ses 73 tests Surefire. Les trois suites Failsafe ont échoué à l’initialisation Testcontainers faute d’accès à la canalisation Docker. La non-régression complète des 86 tests et sa couverture restent à mesurer. Le JAR Access avec le profil Maven spring-cloud a été construit sur l’instantané isolé.

## Fichiers et périmètre

- Les dossiers services/config-server, services/discovery-server et services/api-gateway contiennent chacun le POM, le Dockerfile, le guide, les sources, la configuration et les tests.
- Intégration commune dans pom.xml, compose.yml, compose.cloud.yml, .env.example, .dockerignore et README.md.
- Intégration Access dans son POM, son Dockerfile et application-cloud.yml. Les règles métier et migrations restent celles de la référence. L’inscription du compte métier accepte un JWT Keycloak avant la création d’un compte Access.
- Documentation dans docs/adr/ADR-012-spring-cloud.md, docs/architecture/spring-cloud-infrastructure.md et docs/validation/Validate-SpringCloudInfrastructure.ps1.

## Checklist de livraison

- [x] Compatibilité GA, BOM et Java 21.
- [x] Syntaxe des compositions autonome et Cloud vérifiée.
- [x] Instantané Git construit à partir de HEAD en y ajoutant les seuls fichiers nécessaires. Angular, Parcel, les caches, target et les secrets locaux sont exclus de l’instantané de livraison.
- [x] HEAD et access-service-v1.0.0 existent au commit 2ce67fb. Aucun commit, tag ou push effectué.
- [ ] Images Docker et sondes de conteneurs. L’accès à la canalisation Docker est refusé dans cette session.
- [ ] Chaîne réelle Gateway, Access, Keycloak et PostgreSQL, non-régression complète et JWT Keycloak aux deux niveaux.

En déploiement réparti, prévoir TLS pour les échanges Basic. La limite Gateway s’applique par instance. L’auto-préservation Eureka peut ralentir le retrait d’une instance après une panne brutale.

## Commandes PowerShell 5.1

Depuis le backend, renseigner .env et lancer la composition Cloud.

~~~powershell
docker compose -f compose.yml -f compose.cloud.yml --profile cloud up -d --build --wait
~~~

Pour reprendre la validation, utiliser un PowerShell qui peut joindre le moteur Docker.

~~~powershell
$token = Read-Host 'JWT agriculteur actif' -AsSecureString
$expired = Read-Host 'JWT Keycloak expire' -AsSecureString
.\docs\validation\Validate-SpringCloudInfrastructure.ps1 -AccessToken $token -ExpiredToken $expired
~~~

Préparation Git proposée après validation. Regrouper modules et intégration dans un commit atomique pour garder le POM compilable, puis ajouter la documentation dans un second commit. Tag proposé spring-cloud-infrastructure-v1.0.0.

[Annonce officielle Spring Cloud 2026.0.0](https://spring.io/blog/2026/11/20/spring-cloud-2026-0-0-has-been-released/)
