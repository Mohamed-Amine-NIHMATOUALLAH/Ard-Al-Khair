# PHASE BACKEND 1.0.1 — ARD AL KHAIR

Validation de reprise du 29 novembre 2026. Périmètre officiel `C:\Users\Mohamd Amine\Desktop\Ard Al Khair\Ard Al Khair Backend`. Les deux AGENTS.md, les neuf ADR et le rapport 1.0 ont été relus.

## Versions et état de support

| Composant | Version vérifiée et résultat |
|---|---|
| Java | Microsoft OpenJDK 21.0.11 exécuté, LTS compatible avec Boot 4.2.0. Le correctif Microsoft 21.0.13.1 est publié. Le JDK hôte mérite une mise à niveau séparée. |
| Maven Wrapper | Scripts 3.3.4, distribution Maven 3.10.2 GA et maintenue. Exécution sous Java 21. |
| Spring Boot / Security | 4.2.0 / 7.2.0, publications GA figurant dans le train Spring de novembre 2026. Security est géré par le BOM Boot. |
| Springdoc | 3.2.1, GA et matrice explicite pour Boot 4.2.x. |
| Flyway | 12.11.0 GA résolu par le BOM Boot. Redgate publie des versions ultérieures, dont une mise à jour de bibliothèque liée à un avis de sécurité. Une analyse des dépendances effectivement exposées reste à faire avant production. |
| Testcontainers | 2.0.5 GA résolu par le BOM et publié en amont. Validation avec Docker Engine 29.1.2 non démontrée. |
| PostgreSQL | Tag Compose 17.12. Version de maintenance de la branche 17, prise en charge jusqu’au 8 novembre 2029. |
| Keycloak | Image configurée 26.8.2, version GA et correctifs publiés. La matrice serveur prend en charge PostgreSQL 17. Admin Client 26.0.13 fourni séparément par l’éditeur. |
| Docker | Binaire Desktop 4.54.0.212467, client 29.1.2, Compose 2.40.3-desktop.1. Engine 29.1.2 et distribution WSL démarrée signalés par l’utilisateur. Accès serveur refusé dans cette session. |
| Shell | PowerShell 7.6.9 détecté. |

Sources officielles. [Microsoft OpenJDK](https://learn.microsoft.com/en-us/java/openjdk/release-notes) · [Versions Maven maintenues](https://maven.apache.org/docs/history.html) · [Train Spring](https://spring.io/projects/) · [Compatibilité Java Spring Boot](https://docs.spring.io/spring-boot/system-requirements.html) · [BOM Boot](https://docs.spring.io/spring-boot/appendix/dependency-versions/coordinates.html) · [Matrice Springdoc](https://springdoc.org/) · [Notes Flyway](https://documentation.red-gate.com/flyway/release-notes-and-older-versions/release-notes-for-flyway-engine) · [Testcontainers](https://github.com/testcontainers/testcontainers-java/releases/tag/2.0.5) · [Support PostgreSQL](https://www.postgresql.org/support/versioning/) · [Correctifs Keycloak](https://www.keycloak.org/2026/11/keycloak-2682-released) · [Compatibilité PostgreSQL et Keycloak](https://www.keycloak.org/server/db).

## Docker et infrastructure

| Contrôle | Statut | Observation |
|---|---|---|
| Docker Desktop, client, Compose et contexte | PASS | Binaire Desktop 4.54.0 constaté, client et Compose répondent, contexte actif desktop-linux. |
| Engine Linux, inventaires et hello-world | BLOQUE | `docker version`, `docker info`, `docker ps -a`, `docker volume ls` et `docker run --rm hello-world` refusés sur le canal local `dockerDesktopLinuxEngine`. Le contexte default est également refusé. La demande ciblée d’accès au canal a échoué car le chemin du canal n’est pas représentable par l’outil. Cela établit une restriction de cette session et ne diagnostique pas une panne du moteur dans le terminal utilisateur. |
| WSL | BLOQUE | `wsl --status` et `wsl -l -v` renvoient `Wsl/E_ACCESSDENIED` dans cette session. |
| Ports 5432, 9090 et 8081 | PASS | Aucune ligne correspondante dans le relevé TCP de cette session. Nouvelle vérification nécessaire avant démarrage. |
| Variables et configuration Compose | PASS | `.env.example` présent, aucun `.env` observé. Validation Compose avec cinq valeurs éphémères en mémoire. Les mots de passe ne figurent pas dans le rapport. |
| PostgreSQL | NON EXECUTE | Démarrage, disponibilité, persistance, accès aux bases, privilèges et rejet des accès croisés non observables. Le script d’initialisation sépare les propriétaires et révoque `CONNECT` à PUBLIC sur les deux bases. Cette lecture ne démontre pas la politique appliquée à un volume existant. |
| Flyway | NON EXECUTE | Le contrôle d’intégration cible `flyway_schema_history`. Aucun résultat PostgreSQL réel. |
| Keycloak | NON EXECUTE | Démarrage, persistance, découverte OIDC, JWKS et émission des jetons avec l’instance réelle à vérifier. |
| Realm et clients dans le JSON | PASS | Trois rôles officiels. `ard-frontend` public avec Authorization Code et PKCE S256. `ard-access-service` confidentiel, compte de service activé sans rôle d’administration configuré. Flux implicite et mot de passe désactivés pour les deux. Aucun champ secret dans les clients importés. |
| Dockerfile Access Service | PASS | Deux étapes et UID/GID `10001:10001` déclarés. |
| Image et démarrage Access Service par Compose | BLOQUE | Build tenté, refus sur le canal moteur après déplacement du cache Buildx vers le dossier de travail. Connexions applicatives réelles à PostgreSQL et Keycloak à vérifier. |
| Swagger par profil | PASS local / A VALIDER Docker | Swagger UI et OpenAPI répondent HTTP 200 via le JAR en profil local et sans DataSource. Activation Docker et désactivation par défaut vérifiées dans les fichiers de configuration. |

Compose requiert `POSTGRES_ADMIN_PASSWORD`, `ACCESS_DB_PASSWORD`, `KEYCLOAK_DB_PASSWORD`, `KEYCLOAK_ADMIN_USER` et `KEYCLOAK_ADMIN_PASSWORD`. Les paramètres sont référencés dans Compose, et le fichier local est couvert par les règles d’exclusion. Aucun contrôle de recherche de secrets dans un historique Git distant n’a été possible.

## Résultats Maven et sécurité

| Contrôle | Statut | Résultat |
|---|---|---|
| Résolution des dépendances | PASS | `dependency:tree` a réussi. Versions constatées dans le réacteur. |
| Compilation et JAR | PASS | Java 21, compilation principale et tests. JAR Spring Boot repackagé de 78 600 790 octets. |
| Surefire | PASS | 13 réussis, 0 échec, 0 erreur, 0 ignoré. |
| ArchUnit | PASS | 5 règles réussies. |
| Spring Security et JWT | PASS | 8 tests réussis. Santé 200, absence de JWT 401, jeton malformé 401, signature RSA incorrecte 401, expiration 401, mauvais émetteur 401, mauvaise audience 401, jeton valide sans scope metrics 403, avec scope metrics 200. |
| JAR avec profil local | PASS | Sur port isolé et sans DataSource, santé 200, OpenAPI 200, Swagger UI 200 et Prometheus anonyme 401. |
| Failsafe | BLOQUE | 0 réussi, 0 échec d’assertion, 1 erreur d’initialisation, 0 ignoré. Testcontainers signale `Could not find a valid Docker environment`. Les deux méthodes d’intégration PostgreSQL/Flyway et HTTP n’ont pas été exécutées. |
| `.\mvnw.cmd clean verify` | FAIL | Code 1 à l’étape Failsafe après la compilation, Surefire et le packaging. |

Le test de sécurité utilise des clés RSA générées pour les tests, un JWKS HTTP sur la boucle locale et la vraie chaîne Spring Security. Les tests passent par `/actuator/prometheus`, protégé par `SCOPE_metrics`, en complément du contrôle de santé. Aucun endpoint métier de simulation n’a été ajouté.

## Audit Git et callback Angular

- **A VALIDER — historique.** Dans le projet officiel, seul `.github/.git` a été trouvé. Il contient deux fichiers vides, `.gitignore` et `README.md`, et aucun `HEAD` ni `config`. Le backend n’est pas reconnu comme dépôt. Pour les autres dossiers, le processus Git a reçu un refus de changement de répertoire, tandis que l’audit direct des fichiers a confirmé l’absence de métadonnées Git valides aux emplacements inspectés. La recherche ciblée dans Desktop, source et OneDrive a recensé 11 dépôts candidats. Aucun chemin ou remote de leurs configurations ne correspond au projet.
- **A VALIDER — monorepo.** Identifier les remotes ou archives d’origine et sauvegarder les refs. Dans un clone de préparation distinct, importer chaque historique dans son sous-répertoire sans aplatir les commits, par exemple avec `git subtree add` sans `--squash`. Vérifier l’accessibilité des commits et tags d’origine, les branches à conserver, puis comparer les contenus importés aux empreintes officielles avant toute bascule. Demander une autorisation spécifique si aucun historique ne peut être fourni.
- **A VALIDER — callback.** `src/main.ts` définit les routes des pages et renvoie la racine ainsi que les chemins inconnus vers `tableau-de-bord`. `/auth/callback` n’est pas déclaré. `/tableau-de-bord` est une route Angular existante, mais aucune route actuelle ne traite le code et l’état OIDC. Le callback fonctionnel devra être approuvé et implémenté lors de la future intégration Angular.

## Intégrité Angular

**FAIL pour la comparaison exhaustive au dernier relevé.** Sur les 793 fichiers de référence, 792 conservent leur SHA-256 et `validation/phase-4/05-cultures/ferme-premiere-capture.png` a changé. Tous les chemins de référence sont encore présents. Le dernier inventaire contient 801 fichiers, soit huit ajouts depuis la phase 1.0.

Les deux fichiers Markdown suivants figuraient déjà au premier inventaire de reprise :

- `validation/phase-4/05-cultures/CORRECTIONS.md`
- `validation/phase-4/05-cultures/DATA_CONSISTENCY.md`

Six captures ont été relevées entre les deux inventaires de reprise, sous `validation/phase-4/05-cultures/` : `dashboard-after.png`, `exploitations-after.png`, `ferme-after.png`, `parcelle-after.png`, `parcelles-after.png` et `saine-after.png`. L’intervention sur le frontend s’est limitée aux lectures et au calcul d’empreintes. Les écarts observés ont été conservés.

## Fichiers et commandes

- Fichier de test modifié. `services/access-service/src/test/java/ma/ardalkhair/access/infrastructure/security/SecurityConfigurationTest.java`.
- Rapport créé. `docs/validation/PHASE_BACKEND_1_0_1.md`.
- Commandes Docker et Windows. `docker version`, `docker info`, `docker context ls`, `docker compose version`, `docker desktop status`, `wsl --status`, `wsl -l -v`, `docker ps -a`, `docker volume ls`, `docker run --rm hello-world`, `netstat -ano -p tcp`, `docker compose --profile access config --quiet` et `docker compose --profile access build access-service`.
- Commandes Maven. `.\mvnw.cmd -v`, `.\mvnw.cmd clean verify` et `.\mvnw.cmd dependency:tree`, avec Java 21 et redirection du cache vers le dossier de travail. Rapports Surefire et Failsafe consultés.
- Contrôle du JAR. `java -jar` sur un port isolé avec le profil local et la DataSource désactivée, puis sondes via `curl.exe` et arrêt du processus de test.
- Audit en lecture seule. `Get-Content`, `Get-ChildItem`, `rg`, `git rev-parse --show-toplevel`, `git status --short --branch`, `git remote -v`, `Get-FileHash` et `Compare-Object`.

## Décisions restantes

Fournir à la session de validation un accès autorisé au moteur Docker déjà opérationnel. Il restera à démontrer la persistance et l’isolation des bases, lancer Keycloak et Access Service ensemble, vérifier les profils HTTP sur la pile, tester un JWT réellement émis par Keycloak et terminer `.\mvnw.cmd clean verify`. L’organisation Git et le callback Angular restent des validations distinctes. La phase 1.1 requiert une autorisation explicite.

**PHASE BACKEND 1.0.1 — PARTIELLEMENT VALIDEE**

