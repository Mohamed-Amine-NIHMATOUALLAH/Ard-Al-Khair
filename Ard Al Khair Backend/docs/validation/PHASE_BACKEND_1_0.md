# PHASE BACKEND 1.0 — ARD AL KHAIR

Audit et validation du 29 novembre 2026. Dossier officiel `C:\Users\Mohamd Amine\Desktop\Ard Al Khair\Ard Al Khair Backend`.

## 1. État initial

Le dossier principal contenait `.github`, les dossiers backend et frontend, et `docs`. L’énumération récursive a compté 809 fichiers. Le backend Initializr contenait `.idea`, `.mvn`, les wrappers, le POM, `HELP.md`, les attributs et règles Git, et trois fichiers sous `src`. Le Java se limitait à une classe de démarrage et un test de chargement de contexte. La configuration Spring se limitait au nom d’application. Aucune migration SQL initiale. Le POM déclarait Boot 4.2.0, Java 21, MVC, JPA, Flyway, le pilote PostgreSQL, Lombok et trois starters de tests spécialisés.

## 2. Audit Git

| Vérification | Statut | Observation |
|---|---|---|
| Racine, backend, frontend et .github | PASS | Les quatre chemins ont été vérifiés avec Git. Aucun dépôt valide trouvé. |
| Dépôts imbriqués | PASS | Seul `.github/.git` a été trouvé. Il contient un README et un gitignore. Git le rejette et aucun HEAD ni config n’a été trouvé. |
| Branches, remotes, modifications suivies | NON EXECUTE | Les commandes ont été tentées. Git ne peut fournir ces informations en l’absence de dépôt valide. |
| Mise en place du monorepo | A VALIDER | Confirmer l’emplacement d’un éventuel historique officiel ou autoriser l’initialisation. Le dossier imbriqué a été préservé. |

## 3. Versions détectées et retenues

| Élément | Détecté ou retenu |
|---|---|
| Java | 25 dans le PATH. Enforcer et build exécutés avec Microsoft OpenJDK 21.0.11. |
| Maven | 3.9.11 système. Wrapper conservé, scripts 3.3.4 et distribution Maven 3.10.2. |
| Git | 2.47.1.windows.2 |
| Docker / Compose | Client 29.1.2, Compose 2.40.3-desktop.1 |
| Spring Boot et Springdoc | 4.2.0 existant, 3.2.1 choisi selon la matrice officielle |
| PostgreSQL et Keycloak | Images 17.12 et 26.8.2 |
| Java Docker | Temurin 21.0.13.1_2, JDK/JRE Noble |
| Plugins Maven | Compiler 3.16.0, Enforcer 3.6.3, Surefire et Failsafe 3.6.1, JaCoCo 0.8.16, Boot 4.2.0 |

Spring Boot 4.2.0 est une version stable compatible Java 21 et déjà configurée dans le projet. La branche 3.5 n’apporte aucun besoin de compatibilité immédiat. Spring Cloud 2025.1 couvre Boot 4.0 et 4.1 selon la matrice consultée. Access Service se suffit de Spring Boot. Revalider cette matrice au moment de choisir la pile du Gateway.

Sources officielles. [Spring Boot et Java](https://docs.spring.io/spring-boot/system-requirements.html) · [BOM Spring Boot](https://docs.spring.io/spring-boot/appendix/dependency-versions/coordinates.html) · [Spring Cloud](https://spring.io/projects/spring-cloud/) · [Springdoc](https://springdoc.org/#what-is-the-compatibility-matrix-of-springdoc-openapi-with-spring-boot) · [Versions prises en charge par PostgreSQL](https://www.postgresql.org/support/versioning/) · [Keycloak Server et Admin Client](https://www.keycloak.org/downloads) · [Images Temurin](https://github.com/adoptium/containers)

## 4. Dépendances du module

| Dépendance directe | Version | Rôle |
|---|---:|---|
| spring-boot-starter-webmvc | 4.2.0 | REST MVC et serveur |
| spring-boot-starter-validation | 4.2.0 | Validation Jakarta |
| spring-boot-starter-security | 4.2.0 | Chaîne de sécurité, Spring Security 7.2.0 |
| spring-boot-starter-security-oauth2-resource-server | 4.2.0 | Validation OAuth2/JWT et JWKS |
| keycloak-admin-client | 26.0.13 | Futur adaptateur vers l’API Admin Keycloak |
| spring-boot-starter-data-jpa | 4.2.0 | Infrastructure JPA |
| postgresql | 42.7.14 | Pilote JDBC runtime |
| spring-boot-starter-flyway | 4.2.0 | Auto-configuration Flyway |
| flyway-core | 12.11.0 | Exécution des migrations |
| flyway-database-postgresql | 12.11.0 | Support PostgreSQL |
| springdoc-openapi-starter-webmvc-ui | 3.2.1 | Document OpenAPI et Swagger UI |
| spring-boot-starter-actuator | 4.2.0 | Santé et supervision |
| micrometer-registry-prometheus | 1.18.0 | Export Prometheus |
| spring-boot-configuration-processor | 4.2.0 | Métadonnées de configuration |
| spring-boot-starter-test | 4.2.0 | JUnit Jupiter 6.1.3, Mockito 5.24.0 et assertions |
| spring-security-test | 7.2.0 | Support des futurs tests Spring Security |
| spring-boot-testcontainers | 4.2.0 | Connexion Spring à un conteneur de test |
| testcontainers-postgresql | 2.0.5 | PostgreSQL de test isolé |
| testcontainers-junit-jupiter | 2.0.5 | Cycle de vie de test |
| archunit-junit5 | 1.5.1 | Vérification des dépendances entre couches |

## 5. Fichiers et arborescence finale

Racine projet. `AGENTS.md` créé.

```text
Ard Al Khair Backend/
├── .mvn/wrapper/maven-wrapper.properties
├── mvnw, mvnw.cmd, HELP.md, .idea/
├── pom.xml, .gitignore, .gitattributes
├── AGENTS.md, README.md, .env.example, .dockerignore, compose.yml
├── services/access-service/
│   ├── pom.xml, Dockerfile, README.md
│   └── src/
│       ├── main/java/ma/ardalkhair/access/
│       │   ├── AccessApplication.java
│       │   └── infrastructure/security/SecurityConfiguration.java
│       ├── main/resources/
│       │   ├── application.yml, application-local.yml, application-docker.yml
│       │   └── db/migration/V1__baseline.sql
│       ├── test/java/ma/ardalkhair/access/
│       │   ├── AccessApplicationIT.java, ArchitectureTest.java
│       │   └── infrastructure/security/SecurityConfigurationTest.java
│       └── test/resources/application-test.yml
├── infrastructure/
│   ├── postgres/10-create-databases.sh
│   └── keycloak/ard-al-khair-realm.json
├── contracts/
│   ├── openapi/README.md
│   └── events/README.md
└── docs/
    ├── architecture/architecture.md
    ├── adr/ADR-001 à ADR-009
    ├── security/identite-et-acces.md
    └── validation/PHASE_BACKEND_1_0.md
```

Les fichiers et dossiers répertoriés hors wrapper, HELP.md, .idea et fichiers modifiés ci-après ont été créés. Modifications dans le backend. `pom.xml` a été converti en parent Maven, `.gitignore` protège les variables locales et `.gitattributes` fixe les fins de ligne des scripts PostgreSQL.

Les trois fichiers du squelette Initializr ont été archivés hors du projet sous `work/initializr/src`, avec comparaison des empreintes avant retrait. Le point d’entrée a été adapté en `AccessApplication.java`, la propriété de nom en YAML et le test de contexte en test d’intégration PostgreSQL. Aucune application métier supplémentaire n’a été créée.

## 6. Décisions et validations métier à venir

Le realm prévoit les trois rôles métier, le client Angular public à PKCE S256 et le client confidentiel. Le compte de service dispose de zéro permission administrative. Confirmer l’URI de callback exacte avant d’intégrer Angular et approuver la matrice de permissions avant d’activer les appels Admin. L’identité métier sera associée à `iss` et `sub`. Avant de publier un endpoint métier, implémenter le contrôle de l’état du compte à chaque opération protégée pour couvrir les JWT déjà émis. Les règles UML et les propositions de synchronisation sont détaillées dans `docs/security/identite-et-acces.md`.

## 7. Préservation du frontend

**PASS.** Comparaison avant/après de tous les chemins et empreintes SHA-256. 793 fichiers dans les deux inventaires, zéro différence. Aucun dépôt, jeu de données, modèle ni pipeline IA n’a été modifié pendant cette phase.

## 8. Commandes de validation

- `Get-ChildItem -Force -Recurse`, `Get-Content`, `rg --files` et `Get-FileHash` pour l’audit et les inventaires.
- `git rev-parse --show-toplevel`, `git status --short --branch`, `git branch -a`, `git remote -v` sur les quatre chemins.
- `java -version`, `mvn -v`, `mvnw.cmd -v`, `git --version`, `docker version`, `docker compose version`, `netstat -ano -p tcp`.
- `mvnw.cmd -B -ntp verify`, `mvnw.cmd -B -ntp -N validate` et `mvnw.cmd -B -ntp dependency:tree`, avec le JDK 21, cache Maven et paramètres Central dans l’espace de travail. Le wrapper a d’abord échoué en tentant d’écrire dans le cache utilisateur. Le cache local au dossier de travail a résolu ce problème.
- `docker compose --profile access config --quiet`, `docker compose --profile access build access-service`, `docker desktop start --detach`, `docker ps`, `docker manifest inspect`.

## 9. Exécution et suite

| Vérification | Statut | Résultat |
|---|---|---|
| POM parent, Enforcer et résolution Maven | PASS | Le réacteur Maven se charge et les règles Java 21 et Maven passent. dependency:tree réussit sur les deux modules. |
| Compilation Java principale et de test | PASS | Compilation cible Java 21. |
| Commande Maven verify | FAIL | Failsafe a renvoyé le code 1 après erreur d’initialisation Testcontainers. |
| JAR Spring Boot exécutable | PASS | JAR repackagé par Spring Boot. |
| Tests ArchUnit | PASS | 5 exécuté(s), 0 échec(s), 0 erreur(s), 0 ignoré(s). Les packages métier absents sont autorisés par les règles concernées. |
| Test HTTP automatisé sans PostgreSQL | PASS | 1 exécuté(s), 0 échec(s), 0 erreur(s), 0 ignoré(s). Utilise la chaîne de sécurité réelle. |
| Sondes HTTP sans PostgreSQL | PASS | Tomcat de test sur port isolé. HTTP 200 et UP pour la santé. HTTP 401 sur /api/v1/accounts et /actuator/prometheus. |
| Validation Docker Compose | PASS | config --quiet sort à 0, le profil access est reconnu et les trois ports sont liés à 127.0.0.1. |
| Ports 5432, 8081 et 9090 | PASS | Aucun socket à ces ports relevé par netstat au moment de la vérification. |
| Moteur Docker Desktop Linux et WSL | BLOQUE | Le tube dockerDesktopLinuxEngine est introuvable après la tentative de démarrage. WSL renvoie E_ACCESSDENIED. |
| Inspection des manifestes Docker | BLOQUE | Les registres ou leur CDN n’ont pas abouti depuis ce réseau. Les tags Temurin sont publiés dans la liste officielle. |
| Image Access Service | BLOQUE | Build tenté. Après redirection du cache Buildx vers le dossier de travail, l’appel au moteur Linux échoue. |
| PostgreSQL, rôles et bases | NON EXECUTE | Démarrage Compose, isolation des accès et script d’initialisation à vérifier avec le moteur. Le contrôle bash local a également été refusé par Windows. |
| Keycloak et import du realm | NON EXECUTE | Le JSON est lisible. Import, PKCE et émission de jetons restent à vérifier avec l’instance. |
| Testcontainers PostgreSQL et Flyway | BLOQUE | Failsafe a tenté de démarrer Testcontainers. Détection Docker en erreur avant les assertions PostgreSQL. |
| Démarrage Access Service avec PostgreSQL et Keycloak | NON EXECUTE | Le test HTTP isolé établit santé et refus anonyme. Le démarrage de la pile complète et la validation de JWT réels restent à vérifier. |
| Intégrité des fichiers Angular | PASS | 793 fichiers présents avant et après, empreintes SHA-256 identiques. |

Pour la reprise, s’assurer que le moteur Docker est accessible, confirmer les ports 5432, 9090 et 8081, renseigner `.env`, puis relancer le scénario décrit dans le README backend. Vérifier les ports et l’état des services avant démarrage. Un démarrage requiert les secrets locaux et un volume initialisé pour cet environnement.

```powershell
docker compose --profile access config --quiet
docker compose --profile access up --build --wait
Invoke-RestMethod http://127.0.0.1:8081/actuator/health
(Invoke-WebRequest -SkipHttpErrorCheck http://127.0.0.1:8081/api/v1/accounts).StatusCode
.\mvnw.cmd verify
```

**PHASE BACKEND 1.0 — PARTIELLEMENT VALIDEE**

## Annexe — Arbre de dépendances Maven résolu

```text
ma.ardalkhair:access-service:jar:0.1.0
+- org.springframework.boot:spring-boot-starter-webmvc:jar:4.2.0:compile
|  +- org.springframework.boot:spring-boot-starter:jar:4.2.0:compile
|  |  +- org.springframework.boot:spring-boot-starter-logging:jar:4.2.0:compile
|  |  |  +- ch.qos.logback:logback-classic:jar:1.6.6:compile
|  |  |  |  \- ch.qos.logback:logback-core:jar:1.6.6:compile
|  |  |  +- org.apache.logging.log4j:log4j-to-slf4j:jar:2.26.1:compile
|  |  |  |  \- org.apache.logging.log4j:log4j-api:jar:2.26.1:compile
|  |  |  \- org.slf4j:jul-to-slf4j:jar:2.0.20:compile
|  |  +- jakarta.annotation:jakarta.annotation-api:jar:3.0.0:compile
|  |  \- org.yaml:snakeyaml:jar:2.7:compile
|  +- org.springframework.boot:spring-boot-starter-jackson:jar:4.2.0:compile
|  |  \- org.springframework.boot:spring-boot-jackson:jar:4.2.0:compile
|  +- org.springframework.boot:spring-boot-starter-tomcat:jar:4.2.0:compile
|  |  +- org.springframework.boot:spring-boot-starter-tomcat-runtime:jar:4.2.0:compile
|  |  |  +- org.apache.tomcat.embed:tomcat-embed-core:jar:11.0.27:compile
|  |  |  \- org.apache.tomcat.embed:tomcat-embed-websocket:jar:11.0.27:compile
|  |  \- org.springframework.boot:spring-boot-tomcat:jar:4.2.0:compile
|  +- org.springframework.boot:spring-boot-http-converter:jar:4.2.0:compile
|  |  +- org.springframework.boot:spring-boot:jar:4.2.0:compile
|  |  \- org.springframework:spring-web:jar:7.1.0:compile
|  \- org.springframework.boot:spring-boot-webmvc:jar:4.2.0:compile
|     +- org.springframework.boot:spring-boot-servlet:jar:4.2.0:compile
|     \- org.springframework:spring-webmvc:jar:7.1.0:compile
+- org.springframework.boot:spring-boot-starter-validation:jar:4.2.0:compile
|  \- org.springframework.boot:spring-boot-validation:jar:4.2.0:compile
|     +- org.apache.tomcat.embed:tomcat-embed-el:jar:11.0.27:compile
|     \- org.hibernate.validator:hibernate-validator:jar:9.1.6.Final:compile
|        +- jakarta.validation:jakarta.validation-api:jar:3.1.1:compile
|        \- com.fasterxml:classmate:jar:1.8.0:compile
+- org.springframework.boot:spring-boot-starter-security:jar:4.2.0:compile
|  +- org.springframework.boot:spring-boot-security:jar:4.2.0:compile
|  |  \- org.springframework.security:spring-security-config:jar:7.2.0:compile
|  \- org.springframework:spring-aop:jar:7.1.0:compile
|     \- org.springframework:spring-beans:jar:7.1.0:compile
+- org.springframework.boot:spring-boot-starter-security-oauth2-resource-server:jar:4.2.0:compile
|  \- org.springframework.boot:spring-boot-security-oauth2-resource-server:jar:4.2.0:compile
|     +- org.springframework.security:spring-security-oauth2-jose:jar:7.2.0:compile
|     |  +- org.springframework.security:spring-security-oauth2-core:jar:7.2.0:compile
|     |  \- com.nimbusds:nimbus-jose-jwt:jar:10.9.1:compile
|     \- org.springframework.security:spring-security-oauth2-resource-server:jar:7.2.0:compile
+- org.springframework.boot:spring-boot-starter-data-jpa:jar:4.2.0:compile
|  +- org.springframework.boot:spring-boot-starter-jdbc:jar:4.2.0:compile
|  |  \- com.zaxxer:HikariCP:jar:7.1.0:compile
|  +- org.springframework.boot:spring-boot-data-jpa:jar:4.2.0:compile
|  |  +- org.springframework.boot:spring-boot-data-commons:jar:4.2.0:compile
|  |  |  +- org.springframework.boot:spring-boot-persistence:jar:4.2.0:compile
|  |  |  \- org.springframework.data:spring-data-commons:jar:4.2.0:compile
|  |  +- org.springframework.boot:spring-boot-hibernate:jar:4.2.0:compile
|  |  |  +- org.springframework.boot:spring-boot-jpa:jar:4.2.0:compile
|  |  |  |  \- jakarta.persistence:jakarta.persistence-api:jar:3.2.0:compile
|  |  |  +- org.hibernate.orm:hibernate-core:jar:7.4.15.Final:compile
|  |  |  |  +- jakarta.transaction:jakarta.transaction-api:jar:2.0.1:compile
|  |  |  |  +- org.hibernate.models:hibernate-models:jar:1.1.2:runtime
|  |  |  |  \- jakarta.inject:jakarta.inject-api:jar:2.0.1:runtime
|  |  |  \- org.springframework:spring-orm:jar:7.1.0:compile
|  |  +- org.springframework.data:spring-data-jpa:jar:4.2.0:compile
|  |  |  +- org.springframework:spring-tx:jar:7.1.0:compile
|  |  |  \- org.antlr:antlr4-runtime:jar:4.13.2:compile
|  |  \- org.springframework:spring-aspects:jar:7.1.0:compile
|  |     \- org.aspectj:aspectjweaver:jar:1.9.27:compile
|  \- org.springframework.boot:spring-boot-jdbc:jar:4.2.0:compile
|     +- org.springframework.boot:spring-boot-sql:jar:4.2.0:compile
|     +- org.springframework.boot:spring-boot-transaction:jar:4.2.0:compile
|     \- org.springframework:spring-jdbc:jar:7.1.0:compile
+- org.springframework.boot:spring-boot-starter-flyway:jar:4.2.0:compile
|  \- org.springframework.boot:spring-boot-flyway:jar:4.2.0:compile
+- org.springframework.boot:spring-boot-starter-actuator:jar:4.2.0:compile
|  +- org.springframework.boot:spring-boot-starter-micrometer-metrics:jar:4.2.0:compile
|  |  \- org.springframework.boot:spring-boot-micrometer-metrics:jar:4.2.0:compile
|  |     \- org.springframework.boot:spring-boot-micrometer-observation:jar:4.2.0:compile
|  +- org.springframework.boot:spring-boot-actuator-autoconfigure:jar:4.2.0:compile
|  |  \- org.springframework.boot:spring-boot-actuator:jar:4.2.0:compile
|  +- org.springframework.boot:spring-boot-health:jar:4.2.0:compile
|  +- io.micrometer:micrometer-observation:jar:1.18.0:compile
|  |  \- io.micrometer:micrometer-commons:jar:1.18.0:compile
|  \- io.micrometer:micrometer-jakarta9:jar:1.18.0:compile
+- org.keycloak:keycloak-admin-client:jar:26.0.13:compile
|  +- org.keycloak:keycloak-client-common-synced:jar:26.0.13:compile
|  |  +- org.jboss.logging:jboss-logging:jar:3.6.3.Final:compile
|  |  \- org.jboss.logging:commons-logging-jboss-logging:jar:2.0.0.Final:runtime
|  +- com.fasterxml.jackson.core:jackson-core:jar:2.21.8:compile
|  +- com.fasterxml.jackson.core:jackson-annotations:jar:2.21:compile
|  +- com.fasterxml.jackson.datatype:jackson-datatype-jdk8:jar:2.21.8:compile
|  |  \- com.fasterxml.jackson.core:jackson-databind:jar:2.21.8:compile
|  +- com.fasterxml.jackson.datatype:jackson-datatype-jsr310:jar:2.21.8:compile
|  +- com.fasterxml.jackson.jakarta.rs:jackson-jakarta-rs-yaml-provider:jar:2.21.8:compile
|  |  +- com.fasterxml.jackson.jakarta.rs:jackson-jakarta-rs-base:jar:2.21.8:compile
|  |  +- com.fasterxml.jackson.dataformat:jackson-dataformat-yaml:jar:2.21.8:compile
|  |  \- com.fasterxml.jackson.module:jackson-module-jakarta-xmlbind-annotations:jar:2.21.8:compile
|  +- org.eclipse.microprofile.openapi:microprofile-openapi-api:jar:4.1.1:compile
|  +- org.jboss.resteasy:resteasy-client:jar:6.2.15.Final:compile
|  |  +- org.jboss.resteasy:resteasy-client-api:jar:6.2.15.Final:compile
|  |  +- org.jboss.resteasy:resteasy-core-spi:jar:6.2.15.Final:compile
|  |  +- org.jboss.resteasy:resteasy-core:jar:6.2.15.Final:compile
|  |  |  +- org.jboss:jandex:jar:2.4.5.Final:compile
|  |  |  +- org.eclipse.angus:angus-activation:jar:2.0.3:compile
|  |  |  \- com.ibm.async:asyncutil:jar:0.1.0:compile
|  |  +- org.apache.httpcomponents:httpclient:jar:4.5.14:compile
|  |  |  \- org.apache.httpcomponents:httpcore:jar:4.4.16:compile
|  |  +- commons-codec:commons-codec:jar:1.22.1:compile
|  |  +- jakarta.ws.rs:jakarta.ws.rs-api:jar:4.0.0:compile
|  |  \- org.reactivestreams:reactive-streams:jar:1.0.4:compile
|  +- org.jboss.resteasy:resteasy-multipart-provider:jar:6.2.15.Final:compile
|  |  +- jakarta.mail:jakarta.mail-api:jar:2.1.5:compile
|  |  +- org.eclipse.angus:angus-mail:jar:2.0.5:compile
|  |  +- org.apache.james:apache-mime4j-dom:jar:0.8.13:compile
|  |  |  \- org.apache.james:apache-mime4j-core:jar:0.8.13:compile
|  |  +- org.apache.james:apache-mime4j-storage:jar:0.8.13:compile
|  |  \- commons-io:commons-io:jar:2.11.0:compile
|  +- org.jboss.resteasy:resteasy-jackson2-provider:jar:6.2.15.Final:compile
|  |  +- com.fasterxml.jackson.jakarta.rs:jackson-jakarta-rs-json-provider:jar:2.21.8:compile
|  |  \- com.github.java-json-tools:json-patch:jar:1.13:compile
|  |     +- com.github.java-json-tools:msg-simple:jar:1.2:compile
|  |     |  \- com.github.java-json-tools:btf:jar:1.3:compile
|  |     \- com.github.java-json-tools:jackson-coreutils:jar:2.0:compile
|  \- org.jboss.resteasy:resteasy-jaxb-provider:jar:6.2.15.Final:compile
|     +- org.glassfish.jaxb:codemodel:jar:4.0.9:compile
|     +- org.glassfish.jaxb:jaxb-core:jar:4.0.9:compile
|     +- org.glassfish.jaxb:jaxb-jxc:jar:4.0.9:compile
|     +- org.glassfish.jaxb:jaxb-runtime:jar:4.0.9:compile
|     +- org.glassfish.jaxb:txw2:jar:4.0.9:compile
|     +- org.glassfish.jaxb:jaxb-xjc:jar:4.0.9:compile
|     +- org.glassfish.jaxb:xsom:jar:4.0.9:compile
|     +- com.sun.istack:istack-commons-runtime:jar:4.1.2:compile
|     +- com.sun.istack:istack-commons-tools:jar:4.1.2:compile
|     +- com.sun.xml.bind.external:relaxng-datatype:jar:4.0.6:compile
|     \- com.sun.xml.bind.external:rngom:jar:4.0.6:compile
+- org.postgresql:postgresql:jar:42.7.14:runtime
|  \- org.checkerframework:checker-qual:jar:3.55.1:runtime
+- org.flywaydb:flyway-core:jar:12.11.0:compile
|  \- tools.jackson.core:jackson-databind:jar:3.1.8:compile
|     \- tools.jackson.core:jackson-core:jar:3.1.8:compile
+- org.flywaydb:flyway-database-postgresql:jar:12.11.0:compile
+- org.springdoc:springdoc-openapi-starter-webmvc-ui:jar:3.2.1:compile
|  +- org.springdoc:springdoc-openapi-starter-webmvc-api:jar:3.2.1:compile
|  |  +- org.springdoc:springdoc-openapi-starter-common:jar:3.2.1:compile
|  |  |  +- io.swagger.core.v3:swagger-core:jar:3.0.0:compile
|  |  |  |  +- io.swagger.core.v3:swagger-annotations:jar:3.0.0:compile
|  |  |  |  \- io.swagger.core.v3:swagger-models:jar:3.0.0:compile
|  |  |  +- tools.jackson.dataformat:jackson-dataformat-yaml:jar:3.1.8:compile
|  |  |  |  \- org.snakeyaml:snakeyaml-engine:jar:3.0.1:compile
|  |  |  \- org.apache.commons:commons-lang3:jar:3.21.0:compile
|  |  \- org.springframework.boot:spring-boot-web-server:jar:4.2.0:compile
|  +- org.webjars:swagger-ui:jar:5.35.1:compile
|  \- org.webjars:webjars-locator-lite:jar:1.1.5:compile
+- io.micrometer:micrometer-registry-prometheus:jar:1.18.0:compile
|  +- org.jspecify:jspecify:jar:1.0.1:compile
|  +- io.micrometer:micrometer-core:jar:1.18.0:compile
|  |  \- org.hdrhistogram:HdrHistogram:jar:2.2.2:runtime
|  +- io.prometheus:prometheus-metrics-core:jar:1.10.0:compile
|  |  +- io.prometheus:prometheus-metrics-model:jar:1.10.0:compile
|  |  \- io.prometheus:prometheus-metrics-config:jar:1.10.0:compile
|  +- io.prometheus:prometheus-metrics-tracer-common:jar:1.10.0:compile
|  \- io.prometheus:prometheus-metrics-exposition-formats:jar:1.10.0:runtime
|     \- io.prometheus:prometheus-metrics-exposition-textformats:jar:1.10.0:runtime
+- org.springframework.boot:spring-boot-configuration-processor:jar:4.2.0:provided
+- org.springframework.boot:spring-boot-starter-test:jar:4.2.0:test
|  +- org.springframework.boot:spring-boot-test:jar:4.2.0:test
|  +- org.springframework.boot:spring-boot-test-autoconfigure:jar:4.2.0:test
|  +- com.jayway.jsonpath:json-path:jar:3.0.0:test
|  |  \- org.slf4j:slf4j-api:jar:2.0.20:compile
|  +- jakarta.xml.bind:jakarta.xml.bind-api:jar:4.0.5:compile
|  |  \- jakarta.activation:jakarta.activation-api:jar:2.1.4:compile
|  +- net.minidev:json-smart:jar:2.6.1:test
|  |  \- net.minidev:accessors-smart:jar:2.6.1:test
|  |     \- org.ow2.asm:asm:jar:9.11.1:test
|  +- org.assertj:assertj-core:jar:3.27.7:test
|  |  \- net.bytebuddy:byte-buddy:jar:1.18.17:runtime
|  +- org.awaitility:awaitility:jar:4.3.0:test
|  +- org.hamcrest:hamcrest:jar:3.0:test
|  +- org.junit.jupiter:junit-jupiter:jar:6.1.3:test
|  |  +- org.junit.jupiter:junit-jupiter-api:jar:6.1.3:test
|  |  |  +- org.opentest4j:opentest4j:jar:1.3.0:test
|  |  |  +- org.junit.platform:junit-platform-commons:jar:6.1.3:test
|  |  |  \- org.apiguardian:apiguardian-api:jar:1.1.2:test
|  |  +- org.junit.jupiter:junit-jupiter-params:jar:6.1.3:test
|  |  \- org.junit.jupiter:junit-jupiter-engine:jar:6.1.3:test
|  |     \- org.junit.platform:junit-platform-engine:jar:6.1.3:test
|  +- org.mockito:mockito-core:jar:5.24.0:test
|  |  +- net.bytebuddy:byte-buddy-agent:jar:1.18.17:test
|  |  \- org.objenesis:objenesis:jar:3.3:test
|  +- org.mockito:mockito-junit-jupiter:jar:5.24.0:test
|  +- org.skyscreamer:jsonassert:jar:1.5.3:test
|  |  \- com.vaadin.external.google:android-json:jar:0.0.20131108.vaadin1:test
|  +- org.springframework:spring-core:jar:7.1.0:compile
|  |  \- commons-logging:commons-logging:jar:1.4.0:compile
|  +- org.springframework:spring-test:jar:7.1.0:test
|  \- org.xmlunit:xmlunit-core:jar:2.14.0:test
+- org.springframework.security:spring-security-test:jar:7.2.0:test
|  +- org.springframework.security:spring-security-core:jar:7.2.0:compile
|  |  +- org.springframework.security:spring-security-crypto:jar:7.2.0:compile
|  |  +- org.springframework:spring-context:jar:7.1.0:compile
|  |  \- org.springframework:spring-expression:jar:7.1.0:compile
|  \- org.springframework.security:spring-security-web:jar:7.2.0:compile
+- org.springframework.boot:spring-boot-testcontainers:jar:4.2.0:test
|  +- org.springframework.boot:spring-boot-autoconfigure:jar:4.2.0:compile
|  \- org.testcontainers:testcontainers:jar:2.0.5:test
|     +- org.apache.commons:commons-compress:jar:1.28.0:test
|     +- org.rnorth.duct-tape:duct-tape:jar:1.0.8:test
|     |  \- org.jetbrains:annotations:jar:17.0.0:test
|     +- com.github.docker-java:docker-java-api:jar:3.7.1:test
|     \- com.github.docker-java:docker-java-transport-zerodep:jar:3.7.1:test
|        +- com.github.docker-java:docker-java-transport:jar:3.7.1:test
|        \- net.java.dev.jna:jna:jar:5.18.1:test
+- org.testcontainers:testcontainers-postgresql:jar:2.0.5:test
|  \- org.testcontainers:testcontainers-jdbc:jar:2.0.5:test
|     \- org.testcontainers:testcontainers-database-commons:jar:2.0.5:test
+- org.testcontainers:testcontainers-junit-jupiter:jar:2.0.5:test
\- com.tngtech.archunit:archunit-junit5:jar:1.5.1:test
   +- com.tngtech.archunit:archunit-junit5-api:jar:1.5.1:test
   |  \- com.tngtech.archunit:archunit:jar:1.5.1:test
   \- com.tngtech.archunit:archunit-junit5-engine:jar:1.5.1:test
      \- com.tngtech.archunit:archunit-junit5-engine-api:jar:1.5.1:test
```



