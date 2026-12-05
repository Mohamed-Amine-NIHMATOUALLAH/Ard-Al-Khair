# Checklist Access Service V1

Dernière reprise technique: 3 décembre 2026. Les tests locaux HTTP ont été rejoués avec accès réseau local autorisé; Docker n'a pas été relancé depuis Codex.

Le validateur autonome `docs/validation/tests/Validate-AccessServiceInteractive.ps1` utilise exclusivement Authorization Code + PKCE S256 via le navigateur et un callback localhost. Il ne demande ni n'affiche de secret, mot de passe ou jeton, et ne modifie pas Angular.

| Contrôle | Statut |
|---|---|
| Correction du lanceur natif et tests stdout, stderr, exit code, arguments et secrets en PowerShell 7 | PASS |
| Analyse syntaxique des scripts PowerShell 5.1 | PASS |
| Exécution des scripts en PowerShell 5.1 depuis Codex | BLOQUE |
| Reprise réelle du téléchargement Mailpit et de la validation Windows | NON EXECUTE |
| Source email attestée, ancien JWT refusé et authentification récente hors Docker | PASS |
| SQL V7, unicité, rejeu et audit sur moteur embarqué | PASS |
| Confirmation concurrente sur PostgreSQL 17 et Keycloak | BLOQUE |
| Réconciliation automatique hors parcours et callback Angular | NON EXECUTE |
| Consultations administratives et catalogue de droits | PASS |
| Mutations, invitations, rôles modifiables et sessions | NON EXECUTE |
| Garde locale et bootstrap V1 à V6 validés précédemment sur moteur embarqué | PASS |
| Disponibilité réelle du dernier administrateur, JWT MFA réels et permissions du compte de service | BLOQUE |
| Surefire et JAR hors Docker | PASS |
| Reprise Maven package et 44 tests avec réseau local | PASS |
| Sprint mutations administratives, invitations et sessions | PARTIELLEMENT IMPLEMENTE |
| Tests ciblés du sprint final | PASS: 18 réussis |
| Transactional Outbox et réconciliation persistante | NON EXECUTE |
| Transactional Outbox V8 connecté aux mutations | PASS |
| Worker de reprise bornée et `SKIP LOCKED` | PASS |
| Tests Outbox, sécurité et ArchUnit clôture | PASS: 19 réussis |
| Récupération des opérations PROCESSING obsolètes | PASS |
| Client Angular Access Service typé et intercepteur HTTP | PASS |
| Build Angular officiel | PASS: npm run build |
| Parcours Angular OIDC PKCE réel et écrans administratifs | A VALIDER |
| Service OIDC PKCE S256 et callback Angular | IMPLEMENTE, validation realm réel restante |
| TypeScript frontend après intégration OIDC | PASS |
| Diagnostic filtré de l'échec `docker compose up --wait access-service` | PASS |
| Cohérence healthcheck `wget` et image runtime | CORRIGE |
| Nouvelle suite Java complète après correction | FAIL: timeout SecurityConfigurationTest, logs conservés |
| Câblage AdministrationComptes et SessionsComptes | CORRIGE |
| Test de contexte des ports entrants | PASS: 1 réussi |
| Secret compte de service documenté sans exposition | PASS |
| Maven clean verify complet sous Windows | NON EXECUTE |
| Fusion Surefire et Failsafe sur la pile réelle | NON EXECUTE |
| Seuil global JaCoCo 80 % | PASS — 83,20 % lignes |
| Intégration Angular | NON EXECUTE |

## Validation autonome indépendante du frontend

| Contrôle | Statut |
|---|---|
| Découverte OIDC et endpoints d'autorisation | PREPARE |
| Authorization Code + PKCE S256 avec `ard-frontend` | PREPARE — à exécuter depuis Windows |
| Validation JWT issuer, audience et expiration en mémoire | PREPARE — à exécuter depuis Windows |
| Profil, statut et sessions du compte de test | PREPARE — à exécuter depuis Windows |
| Refus des routes anonymes | PREPARE — à exécuter depuis Windows |
| Mailpit readiness | OPTIONNEL — `-VerifierMailpit` |
| Mutations administratives destructives, MFA, invitations et dernier administrateur | NON AUTOMATISE PAR DEFAUT — nécessitent des comptes de test dédiés et une confirmation opérateur |
| Testcontainers, concurrence PostgreSQL, Outbox et récupération après redémarrage | A EXECUTER depuis Windows avec Docker opérationnel |
| Validation frontend Angular | SEPAREE — non requise pour cette validation backend |
| 404 `/api/v1/accounts/me/status` analysé et corrigé dans le validateur | CORRIGE — inscription métier idempotente appelée avant lecture du statut |
| Encodage UTF-8 du callback navigateur | CORRIGE — `ContentEncoding` UTF-8 explicite |
| Traçabilité UML → règles → Java → REST → permissions → tests | LIVREE — `UML_TRACEABILITY_ACCESS_SERVICE.md` |
| Transmission du secret `ard-access-service` au conteneur | CORRIGE — variable Compose obligatoire, sans valeur versionnée |
| Compatibilité CGLIB de `ServiceAdministrationComptes` | CORRIGE — classe non finale, `@Transactional` conservé |
| Contexte Spring avec adaptateurs Keycloak activés | PREPARE — test Testcontainers ajouté, exécution Windows requise |
| Présence contrôleurs administration/sessions et worker Outbox | PREPARE — assertions de contexte ajoutées |
| Nettoyage `HttpListener` et encodage callback | CORRIGE — arrêt tolérant et UTF-8 explicite |
| Contexte Docker du réacteur Maven complet | CORRIGE — `COPY services services`, build ciblé conservé |
| `docker compose --profile access config --quiet` après correction | PASS |
| Build Docker depuis Codex | BLOQUE — accès refusé au verrou Buildx local |
| Correction compilation `AccessApplicationIT` | CORRIGE — ports de consultation et mutation renommés |
| Nombre de fichiers de tests inspectés | PASS — 19 fichiers Java recensés |
| `mvnw.cmd -pl services/access-service -am test-compile` | BLOQUE — dépendances absentes du cache Maven isolé et accès dépôts externes indisponible |
| Typage PostgreSQL de l’expiration email | CORRIGE — `Instant` Java + `cast(:expiration as timestamptz)` |
| Régression demande email expirée | AJOUTEE — test d’intégration Testcontainers |
| Arrêt du worker Outbox avant PostgreSQL de test | CORRIGE — `@DirtiesContext(AFTER_CLASS)` |
| Diagnostic client_credentials Keycloak et Admin API | PREPARE — `Test-KeycloakServiceAccount.ps1`, aucun secret/token affiché |
| Mapping sécurisé des erreurs Keycloak 401/403/404/réseau | CORRIGE — codes Problem Details dédiés |
| Rapport consolidé de stabilisation | LIVRE — `ACCESS_SERVICE_TEST_REPORT.md` |
| Scope Keycloak 26 `kc-admin-api` | CORRIGE — scope par défaut de `ard-access-service` |
| Permission technique `view-realm` | PASS temporaire — lecture des rôles nécessaire au mapping métier |
| Attribution/retrait des trois rôles métier via Admin API | PASS sur comptes de test dédiés |
| Invitation SMTP VERIFY_EMAIL / UPDATE_PASSWORD | PASS — réception Mailpit vérifiée |
| Validation Windows 05/12/2026 | PASS — 65/65, ArchUnit 5/5, Testcontainers PASS |
| JaCoCo domaine | PASS — 97,30 % lignes |
| JaCoCo application | PASS — 96,84 % lignes, objectif 85 % |
| JaCoCo global | PASS — 83,20 % lignes, objectif 80 % |
| Validation Windows complète | PASS — Surefire 73, Failsafe 13, total 86 |
| Admin API utilisateurs et sessions après correction | PASS — HTTP 200 réel |
| Maven clean verify après correction | PARTIEL — Surefire 52/52, Failsafe 3 erreurs Docker named pipe |

## Verdict de la reprise

ACCESS SERVICE PARTIELLEMENT IMPLEMENTE

Les 44 tests locaux disponibles passent après autorisation du loopback. Les lots d'administration mutante, Keycloak réel, sessions, réconciliation, Docker et Angular ne disposent pas encore d'une implémentation ou d'une preuve d'exécution complète.

Voir le [rapport de validation](ACCESS_SERVICE_FINAL_VALIDATION.md).
