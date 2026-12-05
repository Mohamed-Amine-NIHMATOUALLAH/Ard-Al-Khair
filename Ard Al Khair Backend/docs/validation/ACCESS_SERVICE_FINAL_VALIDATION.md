# Rapport de validation Access Service — mission finale autonome V1

## Clôture Outbox et réconciliation — 3 décembre 2026

Le mécanisme local de reprise est désormais implémenté. Flyway V8 crée `access_outbox_operation` avec idempotence, état, tentatives, temporisation, corrélation et diagnostic filtré. `ReconciliationOutboxJpa` enregistre les intentions dans la transaction métier. `ReconciliationWorker` réclame les lignes avec `FOR UPDATE SKIP LOCKED`, applique les opérations Keycloak, borne les tentatives à huit et marque les échecs définitifs `DEAD`. Les opérations de statut, de rôle et de révocation sont effectivement publiées par `ServiceAdministrationComptes`.

| Contrôle | Résultat |
|---|---|
| Compilation avec V8, worker et ports | PASS |
| Tests ciblés clôture | PASS, 19 réussis, 0 échec, 0 erreur |
| Test idempotence et absence de secrets Outbox | PASS |
| Suite Surefire après V8 | 50 rapports individuels sans échec; le journal global a été interrompu par la limite d'exécution de la session pendant Spring Security |
| PostgreSQL 17 et Keycloak réels | A VALIDER depuis Windows avec Docker |
| Angular | NON EXECUTE |

Le système ne revendique pas une transaction distribuée atomique. Les opérations de privilège sont fail-closed localement et les incohérences distantes sont reprises par l'Outbox.

## Intégration Angular — 3 décembre 2026

Le frontend officiel contient désormais `src/app/access-service.ts`, un client Angular typé pour les parcours profil, inscription, administration, rôles, statuts, email et sessions. `main.ts` fournit `HttpClient` et un intercepteur Authorization Bearer basé sur une session mémoire de navigateur. Aucun secret client n'est intégré. Le build officiel `npm run build` est PASS et les templates agricoles n'ont pas été réécrits. Les écrans d'administration dédiés et le parcours OIDC PKCE réel restent à valider avec Keycloak.

La clôture ajoute `oidc-auth.service.ts` avec Authorization Code + PKCE S256, callback `/auth/callback`, renouvellement par session et déconnexion Keycloak, ainsi qu'un chargement du profil réel dans le header via `Account.loadFromBackend()`. La vérification TypeScript actuelle est PASS (`npx tsc --noEmit`).

## Correction du healthcheck Docker — 3 décembre 2026

La commande native en échec est `docker compose --profile access up -d --wait --wait-timeout 300 access-service`. L'image est construite, puis Compose retourne le code 1 pendant l'attente de santé. Le healthcheck déclaré dans `compose.yml` exécute `wget -q -O /dev/null http://127.0.0.1:8081/actuator/health`, tandis que l'étape runtime du Dockerfile ne fournissait pas `wget`. Cette incohérence explique un conteneur potentiellement démarré mais déclaré `unhealthy` et le code 1 de `--wait`.

Le Dockerfile installe désormais `wget` sans secret ni changement de privilèges applicatifs. `NativeValidation.ps1` reconnaît aussi les erreurs Spring, Flyway, JDBC, schema et permissions, et `Validate-AccessService.ps1` affiche jusqu'à vingt lignes de logs Access Service filtrées lorsque cette étape échoue. Un test PowerShell statique vérifie la cohérence healthcheck/runtime.

La suite Java relancée a rencontré une erreur de timeout dans `SecurityConfigurationTest.allowsHealthAndChallengesAnonymousRequests` après le démarrage de Tomcat; ce résultat est conservé comme échec d'environnement/test à investiguer et non comme succès.

## Correction du câblage Spring — 3 décembre 2026

Les journaux Docker ont établi une cause indépendante du healthcheck: `AdministrationMutationController` était créé sans bean `AdministrationComptes`. `ConfigurationComptes` conditionne légitimement ce port applicatif à `IdentitesKeycloak`, lui-même activé seulement lorsqu'un secret de compte de service est injecté. Le profil Compose ne fournissait pas ce secret dans la session fautive. Le démarrage échouait donc sur `UnsatisfiedDependencyException`.

Le contrôleur d'administration et `SessionsController` sont maintenant conditionnels sur leurs ports entrants respectifs. L'implémentation reste fournie par la configuration infrastructure et les vrais adaptateurs PostgreSQL/Keycloak/Outbox; aucun mock de production n'a été ajouté. Le fichier `.env.example` documente `ACCESS_KEYCLOAK_CLIENT_SECRET`. Pour activer réellement les mutations et sessions dans Docker, l'opérateur doit renseigner le secret du client confidentiel `ard-access-service`.

Un test de contexte `AdministrationMutationContextTest` vérifie qu'un port entrant et son contrôleur sont résolus ensemble. Il passe avec succès.

## Sprint final accéléré — implémentation du 3 décembre 2026

Le sprint a ajouté des mutations administratives réelles et leur adaptateur Keycloak. La suite ciblée confirme la compilation, les règles ArchUnit et les contrôles MFA/auto‑modification.

| Élément | Résultat |
|---|---|
| Création conseiller et administrateur | Implémenté |
| Invitation Keycloak et rôles serveur | Implémenté, validation Keycloak réelle à exécuter |
| Activation, blocage, déblocage, désactivation, réactivation | Implémenté |
| Rôles et audit PostgreSQL | Implémenté |
| Sessions personnelles et révocation administrative | Implémenté côté contrat, validation Keycloak réelle restante |
| Protection d'identité Keycloak du dernier administrateur | Garde fail-closed ajoutée, concurrence réelle PostgreSQL/Keycloak restante |
| Tests ciblés ajoutés | 18 réussis, 0 échec, 0 erreur, 0 ignoré |
| Compilation `test-compile` | PASS |

Les lots Transactional Outbox/réconciliation persistante et l'intégration Angular restent ouverts et ne sont pas déclarés terminés.

## Reprise technique du 3 décembre 2026

Les contrôles exécutables sans Docker ont été rejoués dans le backend officiel avec Java 21.0.11, Maven Wrapper et le dépôt Maven local de validation.

| Contrôle | Statut | Preuve |
|---|---|---|
| Compilation et packaging Maven hors Docker | PASS | `work/mission-package.log`, BUILD SUCCESS, JAR produit |
| Tests unitaires, contrôleurs, sécurité HTTP, ArchUnit et UserInfo | PASS | `work/mission-tests-network.log`, 44 réussis, 0 échec, 0 erreur, 0 ignoré |
| `clean verify` avec Surefire et Failsafe | FAIL | Surefire 44/44 PASS; Failsafe 3 erreurs d'initialisation Testcontainers, Docker indisponible dans la session |
| Rapport JaCoCo | PASS | `work/mission-jacoco.log`, rapport produit |
| Couverture domaine | PASS | 72/74 lignes, 97,30 % |
| Couverture application | PASS | 19/22 lignes, 86,36 % |
| Couverture globale | FAIL | 192/311 lignes, 61,74 % et 87/152 branches, 57,24 %; objectif 80 % non atteint |
| Docker, PostgreSQL 17, Keycloak 26 et Mailpit réels | NON EXECUTE | Le canal Docker n'a pas été sollicité depuis Codex conformément à la contrainte opérateur; exécution à faire depuis le terminal Windows utilisateur |
| Mutations administratives, invitations, rôles modifiables, sessions et réconciliation | NON EXECUTE | Les composants restent absents du code vérifié; aucune implémentation spéculative n'a été ajoutée |
| Angular | NON EXECUTE | Aucun fichier frontend touché |

Cette reprise confirme le socle existant et ne permet pas de déclarer la mission finale. Les limites fonctionnelles et les validations externes restent celles détaillées dans les sections historiques ci-dessous.

# Rapport de validation Access Service — reprise V1

## Correctif PowerShell et confirmation d’email — 30 novembre 2026

### Correction PowerShell

Sous Windows PowerShell 5.1, la redirection d’un programme natif dans un pipeline peut transformer stderr en `NativeCommandError` lorsque `ErrorActionPreference` vaut `Stop`. `mailpit Pulling` est un message de progression. Il ne donne pas le statut du processus. Ce diagnostic provient de l’exécution utilisateur sur un Docker Engine accessible.

`NativeValidation.ps1` lance Docker, curl et la commande batch Maven via `System.Diagnostics.Process`, avec encodage des arguments Windows, répertoire explicite, entrée facultative et drainage simultané des deux sorties. Les scripts vérifient le véritable `ExitCode`. Un échec renvoie son code et un diagnostic reconnu. Les sorties natives brutes restent en mémoire. Seuls les diagnostics prédéfinis, les compteurs Maven et les états de services autorisés apparaissent à l’écran. Les scripts ne changent pas les préférences globales.

### Fonctionnalités métier livrées

- La préparation email vérifie l’adresse actuelle via le JWT et UserInfo et crée une intention de 30 minutes. La confirmation V7 exige le sujet, un compte actif, une authentification récente, une nouvelle adresse attestée et la version du profil. Une intention liée à un autre compte ou une preuve antérieure à la préparation ne peut pas mettre à jour la projection.
- La transaction PostgreSQL borne les écritures concurrentes avec la version et l’émission de la preuve, assure l’unicité sans distinction de casse et écrit un audit unique avec la corrélation. Un rejeu accepté renvoie la version courante. Le test JDBC concurrent est compilé et reste à exécuter sur PostgreSQL 17.
- L’email stocké en base est une projection. La source d’autorité reste Keycloak. Une modification distante entre UserInfo et le commit SQL peut rendre la projection obsolète. Aucune autorisation ni notification n’utilise cette projection. Un usager authentifié peut reprendre après interruption. La réconciliation automatique des changements hors parcours, la confirmation dans Angular et le nettoyage périodique restent ouverts.
- Le script de sécurité destiné aux identités de test prépare cinq sondes avec des JWT réellement émis. Il vérifie le refus sans MFA, l’accès avec MFA, le compte bloqué muni d’un ancien jeton, l’interdiction pour le conseiller et une demande de rôle administrateur rejetée pour l’agriculteur. Les jetons sont saisis de manière masquée et seuls les résultats sont affichés.
- Les protections V5 et V6 restent locales. Les droits, l’état opérationnel Keycloak, les mutations administratives, les invitations et la révocation des sessions restent à intégrer. Le code de garde `LAST_ACTIVE_ADMIN_PROTECTED` reste en base. Sa traduction HTTP dans les futures mutations reste à faire.

### Contrôles

| Contrôle | Statut | Résultat |
|---|---|---|
| Lanceur natif | PASS | Dix assertions réellement exécutées sous PowerShell 7.6.9 avec Java et cmd.exe. stdout/stderr séparés, progression stderr et code 0, véritable code 17, diagnostic sans données sensibles, arguments avec guillemets et espaces, entrée multiligne, répertoire de travail et préférences conservées. |
| Windows PowerShell 5.1 | BLOQUE | Le parseur 5.1 accepte les scripts. L’exécution du test dans cette session reçoit AuthorizationManager UnauthorizedAccess. Aucun réglage système ou contournement. |
| Docker et script complet sur la pile | NON EXECUTE | Aucun essai Docker relancé depuis Codex. L’interruption précédente chez l’opérateur concernait le moteur accessible et la progression sur stderr. |
| Maven clean package | PASS | JAR repackagé. 44 tests réussis, 0 échec, 0 erreur, 0 ignoré. |
| SQL V1 à V7 et requêtes email réelles | PASS | PGlite PostgreSQL 19 embarqué, données isolées et connexion unique. Ancienne adresse et émission antérieure refusées, projection confirmée, audit unique, intention consommée et doublon de casse refusé. |
| PostgreSQL 17, JPA et Keycloak réel | BLOQUE | Les tests JDBC, y compris reprise, unicité et concurrence locale, sont compilés. Le parcours authentifié, les permissions effectives et le dernier administrateur opérationnel restent à valider sous Windows. |
| OpenAPI | PASS | Dix chemins chargés par un parseur YAML qui refuse les clés dupliquées. |
| Couverture globale | FAIL | Lignes 192/311 (61,74 %), branches 87/152 (57,24 %). Objectif de lignes 80 %. |
| Couverture domaine et application | PASS | Domaine lignes 72/74 (97,30 %), branches 47/56 (83,93 %). Application lignes 19/22 (86,36 %), branches 4/4 (100,00 %). Objectifs 90 % et 85 %. |
| Maven clean verify complet et fusion réelle | NON EXECUTE | Le script opérateur utilise clean verify et conserve les tests Failsafe. Le dernier journal confirme append=true pour le fichier unique. |

### Couverture JaCoCo par classe, hors Docker

| Classe | Lignes | Branches |
|---|---:|---:|
| `AccessApplication` | 0/3 (0,00 %) | — |
| `ComptesPersonnels` | — | — |
| `ConfirmationChangementEmail` | — | — |
| `ConsultationAdministration` | — | — |
| `ConsultationAdministration$Ligne` | 0/1 (0,00 %) | — |
| `ConsultationAdministration$Page` | 0/1 (0,00 %) | — |
| `ModificationProfilPersonnel` | — | — |
| `PreparationChangementEmail` | — | — |
| `VerificationEmailCourant` | — | — |
| `VersionProfilIncompatible` | 0/1 (0,00 %) | — |
| `StockageComptes` | — | — |
| `ConfigurationComptes` | 0/2 (0,00 %) | — |
| `CompteRepository` | — | — |
| `ConsultationAdministrationJpa` | 0/21 (0,00 %) | 0/2 (0,00 %) |
| `ModificationProfilJpa` | 0/11 (0,00 %) | 0/2 (0,00 %) |
| `PreparationChangementEmailJpa` | 0/10 (0,00 %) | 0/4 (0,00 %) |
| `StockageComptesJpa` | 0/11 (0,00 %) | — |
| `ComptesPersonnelsController$ProfilResponse` | 0/3 (0,00 %) | — |
| `ComptesPersonnelsController$StatutResponse` | 0/1 (0,00 %) | — |
| `ModificationProfilController` | 0/10 (0,00 %) | 0/12 (0,00 %) |
| `CompteProblemHandler` | 0/11 (0,00 %) | — |
| `ComptesPersonnelsController` | 9/23 (39,13 %) | 3/16 (18,75 %) |
| `ChangementEmailController$DemandeConfirmation` | 1/2 (50,00 %) | — |
| `ConsultationAdministrationController` | 9/17 (52,94 %) | 3/14 (21,43 %) |
| `SecurityConfiguration` | 11/13 (84,62 %) | 1/2 (50,00 %) |
| `VerificationEmailKeycloak` | 19/22 (86,36 %) | 10/12 (83,33 %) |
| `Compte` | 21/23 (91,30 %) | 11/14 (78,57 %) |
| `ChangementEmailController` | 28/30 (93,33 %) | 13/20 (65,00 %) |
| `ConfirmationChangementEmailJpa` | 17/18 (94,44 %) | 6/8 (75,00 %) |
| `AccesCompteRefuse` | 1/1 (100,00 %) | — |
| `CompteIntrouvable` | 1/1 (100,00 %) | — |
| `ConfirmationEmailEnConflit` | 1/1 (100,00 %) | — |
| `ConsultationAdministration$RoleAvecDroits` | 1/1 (100,00 %) | — |
| `FournisseurIdentiteIndisponible` | 1/1 (100,00 %) | — |
| `ReauthentificationRequise` | 1/1 (100,00 %) | — |
| `ServiceComptesPersonnels` | 13/13 (100,00 %) | 4/4 (100,00 %) |
| `AuthentificationRecente` | 3/3 (100,00 %) | 6/6 (100,00 %) |
| `Droit` | 25/25 (100,00 %) | 10/10 (100,00 %) |
| `IdentiteKeycloak` | 5/5 (100,00 %) | 8/12 (66,67 %) |
| `ProfilPersonnel` | 2/2 (100,00 %) | — |
| `Role` | 4/4 (100,00 %) | — |
| `StatutCompte` | 10/10 (100,00 %) | 12/14 (85,71 %) |
| `TransitionCompteInvalide` | 2/2 (100,00 %) | — |
| `CompteEntity` | 3/3 (100,00 %) | — |
| `ChangementEmailController$ActionKeycloak` | 1/1 (100,00 %) | — |
| `ChangementEmailController$VersionConfirmee` | 1/1 (100,00 %) | — |
| `ModificationProfilController$Demande` | 2/2 (100,00 %) | — |

Les mesures hors Docker incluent les classes d’infrastructure avec leurs lignes non couvertes. Les tests Surefire et Failsafe utilisent le même fichier JaCoCo avec `append=true` configuré. La fusion complète est à vérifier lors de `clean verify` dans le terminal Windows.

### Fichiers principaux

`docs/validation/NativeValidation.ps1`, `Validate-AccessService.ps1`, `Initialize-FirstAccessAdministrator.ps1` et les tests PowerShell, migration `V7__verified_email_projection.sql`, adaptateurs de confirmation et préparation, contrôleur de changement d’email, contrat OpenAPI, tests Java, POM JaCoCo et guides métier. Les écritures ont ciblé le backend officiel.

### Validation depuis Windows PowerShell

Depuis le dossier backend, exécuter d’abord les tests isolés du nouveau lanceur, puis contrôler la pile :

```powershell
.\docs\validation\tests\Test-NativeValidation.ps1
.\docs\validation\Validate-AccessService.ps1 -VerifierJwtKeycloak -VerifierSmtpLocal
```

Le second script démarre ou réutilise uniquement la pile locale du projet. Il construit Access Service, contrôle Flyway V1 à V7 et lance Surefire et Failsafe avec `clean verify`. Il ne supprime aucun volume et n’effectue aucune promotion. Pour les scénarios MFA, utiliser seulement les cinq identités de test dédiées, dans un realm de test et avec un niveau ACR réellement lié au MFA, puis lancer :

```powershell
.\docs\validation\tests\Test-AccessSecurityRealJwt.ps1
```

**ACCESS SERVICE PARTIELLEMENT VALIDE**

---

## Finalisation métier V1 — contrôle du 30 novembre 2026

### Fonctionnalités livrées

- Préparation du changement d’email par `POST /api/v1/accounts/me/email-change`. Elle exige le sujet courant, un compte actif et une authentification datant de cinq minutes au plus. Elle journalise la demande et renvoie l’action native Keycloak `UPDATE_EMAIL`. La confirmation de la nouvelle adresse et sa synchronisation PostgreSQL restent à implémenter. Une action Keycloak réussie dans le navigateur ne vaut pas preuve de synchronisation.
- Consultation administrative de comptes, recherche littérale sur nom et prénom, filtres rôle et statut, pagination et catalogue de rôles et droits. Le JWT d’ard-frontend doit porter l’ACR MFA dédié, configuré avec `ACCESS_ADMIN_MFA_ACR` et fixé par défaut à `ard-admin-mfa`. Le rôle et le statut courants viennent de PostgreSQL à chaque lecture. Aucun changement d’affectation ni cumul de rôles n’a été livré.
- Flyway V5 sérialise les changements d’appartenance à l’ensemble des administrateurs locaux actifs. Il rejette un retrait qui laisserait l’ensemble vide avec SQLSTATE 23514 et `LAST_ACTIVE_ADMIN_PROTECTED`. Les comptes Keycloak réellement utilisables et la conversion des mutations administratives vers HTTP 409 restent à faire.
- Flyway V6 et `Initialize-FirstAccessAdministrator.ps1` fournissent un bootstrap opérateur. Le script attend un compte actif, un jeton Keycloak récent accepté par Access Service, le même sujet confirmé par UserInfo et un ACR MFA configuré côté serveur. La fonction SQL, réservée au propriétaire par défaut, sérialise la première promotion, journalise le résultat et accepte le rejeu du même compte. Le script de validation ne déclenche aucune promotion.

### Preuves

| Contrôle | Statut | Résultat |
|---|---|---|
| Compilation, Surefire et JAR | PASS | Java 21 et Maven offline. 36 tests réussis, 0 échec, 0 erreur, 0 ignoré. JAR repackagé. |
| JaCoCo lignes globales | FAIL | 139/265 (52,45 %) avec un objectif de 80 %. Branches 68/124 (54,84 %). |
| JaCoCo domaine et application | FAIL | Domaine 72/74 (97,30 %), branches 47/56 (83,93 %). Application 17/21 (80,95 %), branches 4/4 (100,00 %). |
| Refus du jeton sans le niveau MFA administratif | PASS | Le contrôleur refuse un JWT avec un ACR différent avant tout appel du port administratif. Le rôle en base reste contrôlé par l’adaptateur. |
| SQL V1 à V6 et bootstrap | PASS | Exécutés sur PGlite, moteur PostgreSQL 19 en WASM, connexion unique et données isolées. Rejeu du même candidat, refus d’un candidat en attente et d’un second candidat après initialisation, audit unique, privilège PUBLIC révoqué et refus de retirer le dernier administrateur. |
| PostgreSQL 17 concurrent, JPA et Keycloak réel | BLOQUE | Les trois suites d’intégration compilent. Aucune commande vers Docker lors de cette reprise. Les scénarios de concurrence sont destinés au terminal Windows. |
| OpenAPI et scripts | PASS | YAML analysé avec refus des clés doublons, neuf chemins. Les deux scripts valident leur syntaxe dans Windows PowerShell 5.1. Exécution opérateur non déclenchée. |
| Maven clean verify complet | NON EXECUTE | Le package hors Docker a été exécuté. La validation complète est réservée au terminal Windows. |

### Couverture par classe, hors Docker

| Classe | Lignes | Branches |
|---|---:|---:|
| `AccessApplication` | 0/3 (0,00 %) | — |
| `ComptesPersonnels` | — | — |
| `ConsultationAdministration` | — | — |
| `ConsultationAdministration$Ligne` | 0/1 (0,00 %) | — |
| `ConsultationAdministration$Page` | 0/1 (0,00 %) | — |
| `ModificationProfilPersonnel` | — | — |
| `PreparationChangementEmail` | — | — |
| `ReauthentificationRequise` | 0/1 (0,00 %) | — |
| `VerificationEmailCourant` | — | — |
| `VersionProfilIncompatible` | 0/1 (0,00 %) | — |
| `StockageComptes` | — | — |
| `ConfigurationComptes` | 0/2 (0,00 %) | — |
| `CompteEntity` | 0/3 (0,00 %) | — |
| `CompteRepository` | — | — |
| `ConsultationAdministrationJpa` | 0/21 (0,00 %) | 0/2 (0,00 %) |
| `ModificationProfilJpa` | 0/11 (0,00 %) | 0/2 (0,00 %) |
| `PreparationChangementEmailJpa` | 0/9 (0,00 %) | 0/4 (0,00 %) |
| `StockageComptesJpa` | 0/11 (0,00 %) | — |
| `ChangementEmailController` | 0/10 (0,00 %) | — |
| `ChangementEmailController$ActionKeycloak` | 0/1 (0,00 %) | — |
| `ComptesPersonnelsController$ProfilResponse` | 0/3 (0,00 %) | — |
| `ComptesPersonnelsController$StatutResponse` | 0/1 (0,00 %) | — |
| `ModificationProfilController` | 0/10 (0,00 %) | 0/12 (0,00 %) |
| `CompteProblemHandler` | 0/8 (0,00 %) | — |
| `ComptesPersonnelsController` | 9/23 (39,13 %) | 3/16 (18,75 %) |
| `ConsultationAdministrationController` | 9/17 (52,94 %) | 3/14 (21,43 %) |
| `SecurityConfiguration` | 11/13 (84,62 %) | 1/2 (50,00 %) |
| `VerificationEmailKeycloak` | 19/22 (86,36 %) | 10/12 (83,33 %) |
| `Compte` | 21/23 (91,30 %) | 11/14 (78,57 %) |
| `AccesCompteRefuse` | 1/1 (100,00 %) | — |
| `CompteIntrouvable` | 1/1 (100,00 %) | — |
| `ConsultationAdministration$RoleAvecDroits` | 1/1 (100,00 %) | — |
| `FournisseurIdentiteIndisponible` | 1/1 (100,00 %) | — |
| `ServiceComptesPersonnels` | 13/13 (100,00 %) | 4/4 (100,00 %) |
| `AuthentificationRecente` | 3/3 (100,00 %) | 6/6 (100,00 %) |
| `Droit` | 25/25 (100,00 %) | 10/10 (100,00 %) |
| `IdentiteKeycloak` | 5/5 (100,00 %) | 8/12 (66,67 %) |
| `ProfilPersonnel` | 2/2 (100,00 %) | — |
| `Role` | 4/4 (100,00 %) | — |
| `StatutCompte` | 10/10 (100,00 %) | 12/14 (85,71 %) |
| `TransitionCompteInvalide` | 2/2 (100,00 %) | — |
| `ModificationProfilController$Demande` | 2/2 (100,00 %) | — |

Les principaux écarts se situent dans les adaptateurs JPA et les contrôleurs dépendants des parcours d’intégration. La couverture complète reste **NON EXECUTE**. Aucune exclusion n’a été ajoutée.

### Fichiers principaux

`Droit`, `AuthentificationRecente`, ports `ConsultationAdministration` et `PreparationChangementEmail`, contrôleurs administratifs et email, adaptateurs JPA, `CompteRepository`, `CompteProblemHandler`, migrations V5/V6, contrats OpenAPI, tests unitaires et trois suites d’intégration. Les scripts Windows, la matrice, les règles métier et les guides de garde et de bootstrap ont été actualisés. Les écritures ciblent le backend officiel. La comparaison en lecture seule avec la référence Angular de la reprise précédente trouve 822 fichiers contre 801, avec 21 ajouts et 7 fichiers modifiés dans les cultures et la documentation de validation. Ces écarts n’ont fait l’objet d’aucune écriture pendant cette intervention. Les modèles IA et les autres projets n’ont fait l’objet d’aucune écriture.

### Limites et validation Windows

Les phases encore ouvertes portent sur la confirmation et la réconciliation de l’email, les invitations, les mutations d’administration et de privilèges, la disponibilité Keycloak du dernier administrateur, les sessions et leur révocation, les permissions du compte de service, l’audit des refus significatifs et les parcours Angular. Le verrou SQL ne verrouille pas Keycloak. L’état distant peut changer entre une consultation et la mutation locale. Un parcours distribué doit rendre ce décalage observable et réconcilier depuis la source d’identité avant d’utiliser une projection pour autoriser une opération.

Depuis le backend dans Windows PowerShell 5.1 :

```powershell
.\docs\validation\Validate-AccessService.ps1 -VerifierJwtKeycloak -VerifierSmtpLocal
```

Le script démarre ou réutilise les conteneurs du projet local, construit Access Service, applique la migration via le démarrage de l’application et vérifie V1 à V6. Il vérifie les refus HTTP anonymes, exécute les tests isolés et ne promeut aucun utilisateur. Les deux options ajoutent des sondes Keycloak et Mailpit. La livraison SMTP et les parcours navigateur restent à tester avec des identités dédiées.

La procédure opérateur distincte `docs/validation/Initialize-FirstAccessAdministrator.ps1` effectue une promotion locale après confirmation. Les conditions d’usage et de récupération figurent dans `docs/security/ACCESS_ADMIN_BOOTSTRAP.md`.

**ACCESS SERVICE PARTIELLEMENT VALIDE**

---

## Reprise V1 — preuve d’email actuelle et SMTP local

| Contrôle | Statut | Résultat |
|---|---|---|
| Commandes demandées et script de validation | BLOQUE | `docker info`, `docker compose --profile access ps -a` et le script ont échoué au premier accès au moteur Linux Docker. |
| Vérification de l’email actuel | PASS | Quatre tests HTTP locaux couvrent l’ancienne adresse, le sujet différent, le booléen strict, le rejet du jeton et la panne amont. Le realm réel reste à tester. |
| Surefire | PASS | 32 réussis, zéro échec, erreur ou test ignoré. |
| Maven clean verify | FAIL | JAR produit. Failsafe a signalé une erreur d’initialisation Docker. Les méthodes PostgreSQL n’ont pas démarré. |
| Couverture JaCoCo | FAIL | Lignes globales 100/172 (58,14 %), domaine 44/46 (95,65 %), application 16/17 (94,12 %). Branches globales 48/88 (54,55 %), domaine 31/40 (77,50 %), application 4/4. L’objectif global reste 80 %. |
| Compose Mailpit et script Windows | PASS | Profil `mail-test` valide, UI liée à 127.0.0.1:8025, aucun port SMTP publié, contrôle readiness défini. Le port 8025 n’apparaît pas dans le relevé TCP. Analyse syntaxique PowerShell 5.1 réussie. |
| Livraison de messages et parcours réel Keycloak | NON EXECUTE | Mailpit ne peut démarrer depuis cette session. Le realm existant doit recevoir la configuration décrite dans le guide. |
| Administration, droits, dernier administrateur, changement d’email et réconciliation | NON EXECUTE | Implémentation et tests réels à poursuivre. |

L’activation exige désormais un JWT validé par Spring Security, une échéance encore valide et une confirmation UserInfo obtenue au moyen du même jeton. La réponse Keycloak doit confirmer le même `sub`, la même adresse et un véritable booléen `email_verified`. Un écart refuse l’activation. Une panne du fournisseur renvoie 503 sans détails sensibles. Le contrôle SQL conserve les protections de rôle et de statut. La lecture distante et la mutation SQL sont deux opérations distinctes. Une modification simultanée de l’adresse entre ces deux étapes reste un risque résiduel à couvrir avec le parcours de changement d’email.

Le guide `docs/security/KEYCLOAK_LOCAL_MAIL.md` décrit le réglage idempotent du realm existant sans suppression ni réimport complet, l’usage de Mailpit local et le test de l’ancien jeton. Le script accepte désormais `-VerifierSmtpLocal` en complément de `-VerifierJwtKeycloak`. Migrations, frontend et modèles IA sont hors des écritures de cette reprise.

[Implémentation Keycloak UserInfo](https://github.com/keycloak/keycloak/blob/main/services/src/main/java/org/keycloak/protocol/oidc/endpoints/UserInfoEndpoint.java) · [Mailpit 1.34.0](https://github.com/axllent/mailpit/releases/tag/v1.34.0)

**ACCESS SERVICE PARTIELLEMENT VALIDE**

---


## Résultats de la reprise

| Contrôle | Statut | Résultat |
|---|---|---|
| Baseline de reprise | PASS | Les rapports précédents confirment 25 tests hors Docker, dont 0 ignoré. |
| Compilation et JAR | PASS | Java 21 et JAR Spring Boot repackagé. |
| Surefire | PASS | 28 réussis, 0 échec, 0 erreur, 0 ignoré. |
| Testcontainers PostgreSQL | BLOQUE | 0 réussi, 1 erreur d’initialisation, 0 ignoré. Les cinq méthodes d’intégration sont restées sans exécution. |
| Maven clean verify | FAIL | Le réacteur a compilé, testé et construit le JAR. Failsafe a arrêté la vérification pendant l’initialisation Docker. |
| JaCoCo | FAIL | Lignes globales 79/141 (56,03 %), domaine 44/46 (95,65 %), application 15/16 (93,75 %). Branches globales 38/64 (59,38 %), domaine 31/40 (77,50 %), application 4/4. Objectif global de 80 % en attente. |
| Docker et script demandé | BLOQUE | `docker info` et `Validate-AccessService.ps1` ont été exécutés. Le canal Docker Desktop Linux a renvoyé un refus d’accès. Configuration Compose et analyse syntaxique Windows PowerShell 5.1 valides. |
| Frontend | FAIL | 801 fichiers avant et après, avec deux empreintes différentes sous `validation/phase-4/05-cultures/` : `parcelle-after.png` et `parcelles-after.png`. Les opérations sur le frontend se sont limitées aux lectures et empreintes. |
| Modèles IA | PASS | Les écritures de cette reprise ciblent exclusivement le backend Access Service et ses documents. |

## Travail livré et décisions

La V1 approuvée a remplacé l’ancienne règle d’approbation administrative de tout agriculteur. Le chemin `POST /api/v1/accounts/register` et son alias historique acceptent un JWT du client Angular. La preuve d’email vérifié provient du booléen `email_verified` du jeton signé. SQL fixe le rôle, garantit l’unicité sur `iss, sub` et conditionne l’activation à un agriculteur encore en attente. Flyway V3 ajoute l’audit de création et d’activation. Une relance conserve les comptes bloqués ou désactivés. Le test de concurrence et d’audit PostgreSQL est compilé, mais reste bloqué par Docker.

Le realm d’installation neuve active l’inscription publique et la vérification d’email natives. Le realm existant requiert les réglages équivalents et un SMTP opérationnel. Le backend crée le statut EN_ATTENTE à la première synchronisation authentifiée, puis ACTIF dès la réception de la preuve. Une création PostgreSQL précédant la confirmation du lien n’est pas démontrée. Le callback navigateur reste à intégrer. [Guide Keycloak](https://www.keycloak.org/docs/latest/server_admin/) · [Comportement de l’import](https://www.keycloak.org/server/importExport)

Flyway V4 et `PATCH /api/v1/accounts/me` ajoutent nom, prénom et téléphone. Le sujet du JWT fixe le compte cible et le SQL exige un compte actif avec la version attendue. Les tests couvrent l’acceptation des champs personnels et le rejet d’un champ protégé. Le scénario SQL de concurrence reste à exécuter. Le changement d’email, l’administration, la révocation, l’audit des autres opérations et la réconciliation restent à implémenter. Le catalogue de droits et la protection du dernier administrateur sont approuvés. Leurs mécanismes d’exécution restent à construire.

Fichiers principaux : `V3__access_account_audit.sql`, `V4__access_personal_profile.sql`, domaine Compte, ports, adaptateurs JPA, contrôleurs, tests, realm Keycloak, contrat OpenAPI, ADR-010 et guides de sécurité et validation. Les anciennes migrations sont conservées.

## Reproduction

Depuis le backend, exécuter `docker info --format '{{.ServerVersion}}'` puis `.\docs\validation\Validate-AccessService.ps1` dans le terminal Windows disposant du moteur. Le script contrôle désormais Flyway V1 à V4. L’option `-VerifierJwtKeycloak` exerce la vérification d’un JWT réellement émis. Les permissions du compte de service et le parcours navigateur nécessitent des tests distincts.

**ACCESS SERVICE PARTIELLEMENT VALIDE**

---

## Historique de la validation précédente

## État initial et périmètre

Le socle Spring Boot possédait la protection JWT, des profils, Docker Compose et Flyway V1. Les anciens rapports locaux indiquaient 5 tests ArchUnit, 8 tests Spring Security et 2 tests d’intégration réussis. Ce résultat historique précède les changements de cette intervention. Le README, les deux AGENTS.md, les ADR, les rapports de validation et les contrats présents ont été consultés. Le cahier complémentaire a fourni un diagramme logique proposé et des règles à faire approuver.

## État livré

- Domaine Java indépendant, UUID, identité par `iss` et `sub`, rôle initial fixé côté serveur, transitions et dates UTC.
- Adaptateur Spring Data JPA et migration Flyway V2 sur `access_account`. Unicité de l’identité, contraintes SQL, version optimiste réservée aux futures mutations, inscription atomique et idempotente.
- Inscription d’une identité Keycloak préexistante, statut personnel et lecture du profil d’un compte actif. Le sujet du JWT détermine le compte. Les routes personnelles requièrent le client OAuth `ard-frontend`. Une demande d’inscription avec un corps est refusée. Le contrat initial utilise `/registration`, et le choix final avec `/register` de la proposition reste **A VALIDER** avant intégration Angular.
- Contrat OpenAPI, diagrammes, règles, matrice de permissions, permissions Keycloak, protection du dernier administrateur et script Windows PowerShell 5.1 de reprise.

## Résultats

| Contrôle | Statut | Résultat |
|---|---|---|
| Référence historique avant changements | PASS | Les rapports locaux confirment 15 réussites, dont 2 en intégration. |
| Réacteur, compilation et JAR Spring Boot | PASS | Enforcer et compilation Java 21, puis JAR repackagé. |
| Surefire | PASS | 25 réussis, 0 échec, 0 erreur, 0 ignoré. Les suites couvrent 7 cas domaine, 3 cas d’application, 2 cas contrôleur, 8 cas HTTP/JWT et 5 règles ArchUnit. |
| JWT HTTP avec JWKS de test | PASS | Signature, audience, issuer, expiration, refus anonyme et scope insuffisant. Refus du compte technique sur une API personnelle via test contrôleur. |
| Testcontainers | BLOQUE | 0 réussi, 1 erreur d’initialisation, 0 ignoré. Les 3 méthodes d’intégration n’ont pas démarré. Le moteur refuse son canal Windows à Codex. |
| `.\mvnw.cmd clean verify` | FAIL | Code 1 dans Failsafe après Surefire et le packaging. |
| JaCoCo, lignes et branches | FAIL | Lignes globales 65/98 (66,33 % contre un objectif proposé de 80 %), domaine 37/38 (97,37 %), application 10/10 (100 %). Branches globales 30/40 (75 %), domaine 27/34 (79,41 %), aucune branche bytecode JaCoCo dans la couche application. Rapport produit sans les tests Docker. |
| Analyse des dépendances Maven | PASS | `dependency:analyze-only` s’achève avec succès et avertissements. Les starters, modules d’auto-configuration et pilotes sont chargés indirectement. Keycloak Admin Client et les bibliothèques de test réservées aux phases futures ont été identifiés et conservés. Un scan CVE exhaustif reste à exécuter. |
| Mockito et agent Java | PASS | Aucun avertissement d’attachement dynamique détecté dans le dernier journal. JaCoCo utilise l’agent configuré par Maven. |
| Compose et script Windows | PASS | Validation Compose 0 et analyse syntaxique PowerShell 5.1 réussie. L’exécution du script Windows 5.1 dans cette session est refusée par les protections locales. La sonde directe du moteur Docker confirme le refus d’accès. |
| PostgreSQL, Flyway V2 et isolation | BLOQUE | Test JPA dédié prévu dans AccessApplicationIT. Le script Windows ajoute l’authentification sur la base propre, les droits, propriétaires et refus croisés. Aucun résultat serveur actuel. |
| Keycloak, vrai JWT, redémarrage et conteneurs | BLOQUE | Aucune preuve d’exécution de la nouvelle version dans les conteneurs depuis cette session. |
| Angular et modèles IA | PASS | 801 chemins Angular identiques avant et après, sans changement SHA-256. Les écritures sont limitées au backend. Les poids des modèles n’ont pas été trouvés dans le périmètre officiel inspecté. Leur validation fonctionnelle reste NON EXECUTE. |

## Socle, versions et risques

Java Microsoft 21.0.11, Maven 3.10.2, Spring Boot 4.2.0, Security 7.2.0, Springdoc 3.2.1, Flyway 12.11.0 et Testcontainers 2.0.5. Compose cible PostgreSQL 17.12 et Keycloak 26.8.2. Le scan des avis Spring WebAuthn, RSocket et IP consultés couvre d’autres branches que 7.2.0. La revue est ciblée. La comparaison des dépendances transitives à un inventaire CVE complet et le scan d’image restent **NON EXECUTE**. Microsoft publie un correctif plus récent pour Java 21. Redgate publie des versions Flyway ultérieures et des correctifs de bibliothèques. Leur adoption et l’analyse d’impact restent **A VALIDER**. Les versions du projet ont été conservées.

Sources. [BOM Spring Boot](https://docs.spring.io/spring-boot/appendix/dependency-versions/coordinates.html) · [Spring Security](https://docs.spring.io/spring-security/reference/whats-new.html) · [Avis Spring](https://spring.io/security/) · [Matrice Springdoc](https://springdoc.org/) · [Flyway](https://documentation.red-gate.com/flyway/release-notes-and-older-versions/release-notes-for-flyway-engine) · [JDK Microsoft](https://learn.microsoft.com/en-us/java/openjdk/download) · [Support PostgreSQL](https://www.postgresql.org/support/versioning/) · [Keycloak](https://www.keycloak.org/downloads).

Les fichiers définissent un volume PostgreSQL, des sondes de santé, un conteneur Java non-root et trois ports liés à la boucle locale. Le JWT garde l’issuer externe `http://localhost:9090/realms/ard-al-khair` dans les deux profils. Le profil Docker récupère les JWKS par le nom interne `keycloak:8080`. La configuration Compose est validée sans afficher les valeurs de `.env` et le fichier figure dans les exclusions Git. Le test du fichier réel en tant que fichier ignoré dans un dépôt reste **A VALIDER**, le projet officiel ne contenant aucun dépôt valide.

## Décisions métier et travaux restants

**A VALIDER.** Le document historique exige l’activation administrative. La proposition RG-ACC-006 dispense l’agriculteur d’une approbation supplémentaire après vérification. Il faut choisir la source qui prévaut. La proposition ajoute aussi des transitions de désactivation et réactivation, un modèle multirôle et des contrôles pour le dernier administrateur. La création des conseillers et administrateurs, le bootstrap, les mutations administratives et de profil, la révocation, l’audit durable, les droits granulaires Keycloak, la réconciliation et l’intégration Angular restent à réaliser après approbation des règles correspondantes. Le code du domaine spécifie un sous-ensemble de transitions communes. Les transitions ne sont pas exposées par une API administrative.

L’audit Angular a vérifié le routage existant. L’inconnu est redirigé vers le tableau de bord. La route de rappel OIDC et les parcours des trois acteurs devront être validés avec le realm. L’intervention a écrit uniquement dans Access Service et les documents du backend. Aucun modèle IA ni fichier Angular n’a été ciblé par une écriture. L’emplacement Git historique et la stratégie monorepo restent **A VALIDER**.

## Fichiers livrés

- Nouveaux types sous `domain/model`, ports dans `application/port`, service dans `application/service`, configuration et stockage JPA sous `infrastructure`, contrôleur et Problem Details sous `presentation`.
- Migration `V2__access_accounts.sql`, nouveaux tests du domaine, du service et du contrôleur, extension de `AccessApplicationIT.java`.
- README du module actualisé, contrat `contracts/openapi/access-accounts-v1.yaml`, documentation `docs/architecture`, `docs/business` et `docs/security`, script et rapports dans `docs/validation`.

## Reproduction

Sous Windows PowerShell, lancer `docs\validation\Validate-AccessService.ps1` depuis son emplacement officiel. Il vérifie la configuration Compose, l’isolation PostgreSQL et les refus croisés, le realm via la découverte OIDC et ses JWKS, le conteneur Access Service, Flyway V1 et V2, et `.\mvnw.cmd clean verify`. L’option `-VerifierJwtKeycloak` sollicite de manière masquée un JWT déjà émis via un parcours autorisé. Le script exerce alors la vraie chaîne de validation. Le parcours navigateur complet reste à valider.

Dans cette session, les commandes de contrôle incluent `docker info --format '{{.ServerVersion}}'`, `docker compose --profile access config --quiet`, `.\mvnw.cmd clean verify` et `.\mvnw.cmd jacoco:report dependency:analyze-only` avec le JDK existant. Les migrations, tests réels PostgreSQL et scénarios Keycloak sont conditionnés à Docker. Le blocage empêche la validation locale complète et la préparation à la production.

**ACCESS SERVICE PARTIELLEMENT VALIDE.**

## Validation autonome indépendante d'Angular — 3 décembre 2026

Le script `docs/validation/tests/Validate-AccessServiceInteractive.ps1` a été livré pour Windows PowerShell 5.1. Il découvre le fournisseur OIDC, démarre un callback `HttpListener` local, ouvre le navigateur sur Authorization Code Flow avec PKCE S256, vérifie `state`, échange le code avec `code_verifier`, puis conserve le JWT uniquement en mémoire. Il vérifie l'issuer, l'audience `ard-access-service`, l'expiration, le statut/profil/sessions du compte authentifié, les refus anonymes et, en option, la disponibilité Mailpit. Aucun token, secret ou mot de passe n'est écrit dans un fichier ou imprimé.

Commande Windows :

```powershell
Set-Location -LiteralPath 'C:\Users\Mohamd Amine\Desktop\Ard Al Khair\Ard Al Khair Backend'
.\docs\validation\tests\Validate-AccessServiceInteractive.ps1 -VerifierMailpit
```

Le client `ard-frontend` conserve ses contraintes existantes : client public, Authorization Code, PKCE S256, Direct Access Grants désactivé, sans secret. Les opérations destructives (création, désactivation, révocation administrative, protection du dernier administrateur) ne sont pas déclenchées automatiquement par défaut afin de préserver les comptes existants ; elles doivent être exécutées avec des comptes de test dédiés et une confirmation opérateur. Les preuves réelles Keycloak, SMTP/Mailpit, MFA, concurrence PostgreSQL, Outbox et Testcontainers restent à produire depuis Windows avec Docker opérationnel. La validation backend est donc distincte de la validation frontend Angular, qui reste hors périmètre de cette reprise.

Depuis l’environnement Codex du 3 décembre 2026, la découverte OIDC sur `localhost:9090` a été refusée par la sandbox (socket loopback) et Maven n’a pas pu résoudre `repo.maven.apache.org` dans un dépôt local isolé. Le parcours réel doit donc être lancé depuis le terminal Windows autorisé, avec Docker et le cache Maven disponibles.

## Audit UML et correction du 404 — 3 décembre 2026

Le 404 de `Validate-AccessServiceInteractive.ps1` ligne 43 correspondait à `GET /api/v1/accounts/me/status`. Cette route existe dans `ComptesPersonnelsController` et dans OpenAPI. La cause était fonctionnelle : l'utilisateur `agriculteur_test` existait dans Keycloak mais aucune ligne `access_account` ne lui était encore associée dans PostgreSQL. Le script appelle désormais `POST /api/v1/accounts/registration` avant la lecture du statut. L'opération est idempotente et active l'agriculteur lorsque JWT et UserInfo attestent l'email vérifié ; un échec reste bloquant et n'est pas transformé en succès.

Le callback HTTP renvoie maintenant explicitement `ContentEncoding = UTF8`. La matrice UML complète est disponible dans `docs/validation/UML_TRACEABILITY_ACCESS_SERVICE.md`.

L'audit a également constaté que `compose.yml` ne transmettait pas `ACCESS_KEYCLOAK_CLIENT_SECRET` au conteneur. La variable est maintenant obligatoire dans le service `access-service`, sans valeur versionnée. Cela rend réellement disponibles `AdministrationMutationController` et `SessionsController` lorsque le secret est configuré, et fait échouer explicitement la configuration lorsqu'il manque.

Les validations réelles Keycloak/PostgreSQL/Mailpit, les permissions insuffisantes, MFA, le dernier administrateur, Outbox, concurrence et Testcontainers restent à exécuter depuis Windows. Aucun résultat non observé n'est déclaré PASS.

### Procédure Windows PowerShell 5.1 consolidée

```powershell
Set-Location -LiteralPath 'C:\Users\Mohamd Amine\Desktop\Ard Al Khair\Ard Al Khair Backend'
$env:JAVA_HOME = "$env:USERPROFILE\.jdks\ms-21.0.11"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"

if (-not $env:ACCESS_KEYCLOAK_CLIENT_SECRET) {
    $s = Read-Host 'Secret ard-access-service (saisie masquée)' -AsSecureString
    $b = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($s)
    try { $env:ACCESS_KEYCLOAK_CLIENT_SECRET = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($b) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($b) }
}

docker compose --profile access config --quiet
docker compose --profile access up -d --wait --wait-timeout 300 postgres keycloak access-service
.\mvnw.cmd clean verify
.\docs\validation\tests\Validate-AccessServiceInteractive.ps1 -VerifierMailpit
```

La valeur du secret n'est jamais imprimée par cette procédure. Le compte de test doit être dédié ; les opérations d'administration destructives doivent être exécutées dans une base/realm de validation isolés.

## Correction CGLIB — 4 décembre 2026

Les journaux Docker ont identifié `Cannot subclass final class ServiceAdministrationComptes`. La classe portait des méthodes `@Transactional` et était créée par `ConfigurationComptes`; Spring devait donc créer un proxy CGLIB. La correction minimale consiste à retirer uniquement le modificateur `final` de cette classe applicative. Aucun contrôle, annotation transactionnelle, port ou adaptateur n'a été supprimé. Les services personnels et de sessions restent `final` car ils ne portent pas de conseil transactionnel de classe.

`AccessApplicationIT` active maintenant `ACCESS_KEYCLOAK_CLIENT_SECRET` dans le contexte de test et vérifie la présence de `IdentitesKeycloak`, `AdministrationComptes`, `SessionsComptes`, des contrôleurs correspondants, du worker de réconciliation et d'un proxy AOP transactionnel. Ce test nécessite Testcontainers/PostgreSQL réel ; il reste à exécuter depuis Windows.

Le validateur PowerShell protège désormais l'arrêt de `HttpListener` contre `ObjectDisposedException`, conserve le diagnostic HTTP réduit au code de statut et nettoie les variables sensibles en mémoire.

## Correction du contexte Docker Maven — 4 décembre 2026

Le Dockerfile d'Access Service copiait uniquement `services/access-service`. Le POM parent déclarant aussi `services/parcel-service`, Maven échouait avant toute compilation avec `Child module ... does not exist`. Le Dockerfile copie maintenant le répertoire `services` complet, ce qui rend disponibles tous les modules déclarés et les futurs modules ajoutés au réacteur. La compilation reste ciblée par `-pl services/access-service -am`; aucun autre microservice n'est empaqueté par cette image.

Le `.dockerignore` conserve les sources et POM des services et exclut uniquement les sorties `target`, les métadonnées IDE, Git et les fichiers `.env`. La validation `docker compose --profile access config --quiet` est PASS. Le build Docker n'a pas pu être exécuté depuis Codex à cause d'un refus d'accès au verrou local Buildx ; la commande Windows reproductible est fournie ci-dessous.

## Correction compilation des tests — 4 décembre 2026

`AccessApplicationIT` injectait deux ports sous le même nom `administration`. Le champ de mutation est maintenant `administrationComptes` (`AdministrationComptes`) et le champ de lecture `consultationAdministration` (`ConsultationAdministration`). Les appels `roles`, `rechercher` et `compte` ciblent désormais le port de consultation, sans modification des interfaces métier.

Les 19 fichiers Java de tests ont été recensés. La compilation `test-compile` a été lancée avec `-pl services/access-service -am`, mais n'a pas pu atteindre la phase de compilation dans Codex : le dépôt Maven isolé ne contient pas plusieurs dépendances et les dépôts externes sont inaccessibles. Aucun `maven.test.skip` ni suppression de test n'a été utilisé.

## Correction SQL email et cycle de vie Testcontainers — 4 décembre 2026

`CompteRepository.auditDemandeEmailActif` recevait `Instant maintenant` mais construisait l'échéance SQL par `:maintenant + interval '30 minutes'`. PostgreSQL pouvait alors inférer un type `interval` pour l'expression. L'échéance est désormais calculée en Java avec `Instant.plus(Duration.ofMinutes(30))` puis transmise par un paramètre `Instant expiration`, explicitement casté en `timestamptz`. La durée métier de 30 minutes et UTC sont inchangées. La comparaison de confirmation caste également `:emission` en `timestamptz`.

Un test d'intégration vérifie que l'échéance est bien dans la fenêtre de 30 minutes et qu'une demande expirée est refusée. `AccessApplicationIT` porte `@DirtiesContext(AFTER_CLASS)` afin de fermer le scheduler/worker Outbox avant l'arrêt du conteneur PostgreSQL ; aucun mécanisme Outbox de production n'est désactivé.

## Audit Keycloak technique — 4 décembre 2026

Le client `ard-access-service` est bien déclaré confidentiel avec `serviceAccountsEnabled=true`, mais le fichier de realm ne versionne ni son secret effectif ni les rôles `realm-management` du compte de service. Le 401 observé sur `getUserSessions()` ne peut donc pas être déclaré une simple erreur de permission : il faut distinguer secret/client_credentials invalide (401), permission insuffisante (403), sujet absent (404) et indisponibilité réseau. Le script `Test-KeycloakServiceAccount.ps1` réalise ces deux contrôles séparément depuis Windows sans imprimer les données sensibles.

Les appels de sessions Keycloak sont désormais encapsulés dans une erreur technique sécurisée (`KEYCLOAK_ADMIN_UNAUTHORIZED`, `KEYCLOAK_ADMIN_FORBIDDEN`, `KEYCLOAK_IDENTITY_NOT_FOUND`, `KEYCLOAK_UNAVAILABLE` ou `KEYCLOAK_ADMIN_HTTP_ERROR`) rendue en RFC 9457 HTTP 502. Une panne du compte de service n'est plus exposée comme une erreur 401 de l'utilisateur.
## Clôture technique Keycloak et SMTP — 5 décembre 2026

Le compte de service `ard-access-service` porte temporairement `query-users`, `view-users`, `manage-users`, `view-realm` et le scope `kc-admin-api`, sans rôle interdit. Les lectures de rôles et l'attribution/retrait de `AGRICULTEUR`, `CONSEILLER_AGRICOLE` et `ADMINISTRATEUR` ont réussi sur des comptes de test dédiés. La configuration SMTP locale `mailpit:1025` a livré les actions `VERIFY_EMAIL` et `UPDATE_PASSWORD` dans Mailpit.

La validation Docker/Testcontainers complète reste bloquée depuis Codex par le socket Docker Desktop. Le script `docs/validation/Finalize-AccessService.ps1` collecte désormais les résultats et utilise le dépôt Maven isolé `.maven-codex-repo`.

## Verdict Windows final — 5 décembre 2026

La validation complète Windows a réussi : Java 21, Docker 29.1.2, Compose, build/redéploiement, Actuator, OIDC, Mailpit, `clean verify`, Testcontainers, Flyway et JaCoCo. Les rapports XML archivés indiquent 73 tests Surefire et 13 tests Failsafe, soit 86/86 réussis, sans échec, erreur ou test ignoré. La couverture cumulée de 54 classes est de 97,30 % lignes domaine, 96,84 % application et 83,20 % globale. Les exigences de couverture sont satisfaites.

Les preuves sont archivées dans `docs/validation/evidence/final-20261205-194849`. Les scénarios métier Keycloak, SMTP, rôles, sessions, Outbox et protection du dernier administrateur sont couverts par les tests automatisés et la validation Windows rapportée. Les limitations restantes sont celles d'un environnement local : aucune preuve de production, aucun fournisseur SMTP de production et aucune validation Angular dans ce périmètre.
