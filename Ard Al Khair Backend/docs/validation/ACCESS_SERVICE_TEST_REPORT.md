# Access Service — rapport de stabilisation

Date : 4 décembre 2026

## Résultats hérités fournis par l'exécution Windows

- Surefire : 52 réussis.
- Failsafe/Testcontainers : 12 exécutés, 9 réussis, 3 erreurs liées au typage SQL de l'expiration email.
- Démarrage Spring, PostgreSQL 17.12, Flyway V1–V8 et bootstrap administrateur : réussis selon le rapport Windows.

## Corrections de cette reprise

- `CompteRepository` et `PreparationChangementEmailJpa` : expiration calculée avec `Instant + 30 minutes`, paramètre casté `timestamptz`.
- `AccessApplicationIT` : test de demande expirée et fermeture du contexte après la classe pour arrêter le worker Outbox avant PostgreSQL.
- `KeycloakIdentitesAdapter` : erreurs Admin API sessions distinguées (401, 403, 404, réseau) et exposées par codes Problem Details sécurisés, sans stack trace ni secret.
- Validateur PowerShell : scripts UTF-8 BOM et diagnostic `client_credentials` séparé de l'appel Admin API.

## Diagnostic Keycloak

Le client `ard-access-service` est confidentiel et son compte de service est activé dans le realm JSON. Le fichier importé ne contient toutefois ni secret effectif ni rôles `realm-management`. Un HTTP 401 sur l'obtention/utilisation du jeton indique d'abord un secret qui ne correspond pas au secret réellement enregistré pour le client importé ; un manque de rôle produit normalement 403. Le script `docs/validation/tests/Test-KeycloakServiceAccount.ps1` vérifie ces deux étapes sans imprimer les données sensibles.

## Validation à exécuter depuis Windows

```powershell
Set-Location -LiteralPath 'C:\Users\Mohamd Amine\Desktop\Ard Al Khair\Ard Al Khair Backend'
.\mvnw.cmd -B -ntp -pl services/access-service -am clean verify
.\docs\validation\tests\Test-KeycloakServiceAccount.ps1 -Subject '<SUBJECT_DE_TEST>'
.\docs\validation\tests\Validate-AccessServiceInteractive.ps1 -VerifierMailpit
```

Ne jamais copier un token dans le rapport. Le succès final reste conditionné à l'exécution de ces contrôles réels et à la confirmation des rôles minimaux du compte de service.

## Reprise autonome du 4 décembre 2026

Le script de diagnostic charge maintenant `.env` localement lorsque la variable de processus est absente, puis affiche uniquement l'issuer, l'audience, le client autorisé et l'expiration du jeton technique. Le secret et le jeton restent en mémoire et sont nettoyés.

Depuis Codex, l'accès au socket Docker Desktop et aux ports loopback Windows a été refusé par la sandbox ; aucun état Docker ou appel Admin API réel n'est donc déclaré PASS dans cette reprise. La cause exacte du 401 doit être confirmée par `Test-KeycloakServiceAccount.ps1` : secret/client credentials (401) ou permission realm-management (403). Le JSON de realm active le compte de service mais ne versionne pas ses rôles techniques.

## Vérification réelle du 4 décembre 2026

- Actuator Access Service : PASS (`UP`).
- OIDC discovery : PASS.
- Java 21.0.11 et Maven 3.10.2 : PASS.
- Compilation principale : BUILD SUCCESS.
- Surefire : 52 réussis, 0 échec, 0 ignoré.
- Attribution autorisée `query-users` et `view-users` : PASS via Admin API.
- Projection dans le scope client `ard-access-service` : PASS.
- Nouveau jeton : issuer et client corrects ; `management_roles=view-users,query-groups,query-users`.
- Admin API `/admin/realms`, `/users` et `/sessions` : toujours HTTP 401.

Le jeton est donc émis et porte les rôles, mais Keycloak refuse encore son authentification Admin API. Le prochain diagnostic doit porter sur la validation d'audience/issuer du client `security-admin-console`, la configuration hostname et les journaux Keycloak. Docker reste inaccessible depuis Codex, donc le réseau interne `keycloak:8080` et les logs serveur ne sont pas observables ici.

## Résolution HTTP 401 — 4 décembre 2026

La documentation Keycloak 26 indique que l'Admin REST API exige désormais le scope intégré `kc-admin-api` en plus de l'audience Admin API. Le scope a été ajouté comme scope par défaut de `ard-access-service`; `security-admin-console` n'a pas été modifié. Nouveau résultat :

- audience : `http://localhost:9090/admin/realms/ard-al-khair,realm-management` ;
- scope : `email kc-admin-api profile` ;
- rôles : `view-users,query-users` (avec `query-groups` composite) ;
- `/admin/realms` : HTTP 200 ;
- `/admin/realms/.../users` : HTTP 200 ;
- `/admin/realms/.../users/.../sessions` : HTTP 200.

Cause racine : absence du scope `kc-admin-api`, et non un header Bearer perdu ni un secret invalide. Le script transmet correctement `Authorization: Bearer <access_token>`; aucune redirection n'est observée.

## Validation des mutations Keycloak — 4 décembre 2026

Après autorisation temporaire, `manage-users` a été attribué au compte de service et ajouté au mapping du client. Le jeton contient alors `manage-users`, `view-users`, `query-users`, `query-groups` et `kc-admin-api`.

Sur un compte de test dédié, les opérations suivantes ont réussi via Admin API : création, lecture, modification, activation/désactivation, réactivation et consultation des sessions. L'attribution d'un rôle métier a retourné HTTP 403 et l'envoi d'actions `VERIFY_EMAIL`/`UPDATE_PASSWORD` a retourné HTTP 500; ces fonctionnalités restent NON VALIDÉES. Le compte de test a été supprimé après les essais.

La configuration est reproductible par `docs/validation/tests/Configure-KeycloakAccessService.ps1 -IncludeManageUsers`. Aucun secret n'est versionné et aucun rôle système interdit n'est attribué. `manage-users` reste à analyser pour déterminer si une permission Keycloak plus restrictive peut remplacer ce rôle.

## SMTP local et invitations — 5 décembre 2026

La configuration effective du realm `ard-al-khair` était vide (`smtpServer={}`), ce qui expliquait le HTTP 500. Elle a été corrigée localement vers `mailpit:1025`, expéditeur `noreply@ard.example.test`, SSL/STARTTLS/authentification désactivés. `registrationAllowed`, `verifyEmail` et `resetPasswordAllowed` sont activés pour ce realm de développement; aucun secret SMTP n'est utilisé.

Preuves réelles : `VERIFY_EMAIL` reçu dans Mailpit, puis invitation combinée `VERIFY_EMAIL` + `UPDATE_PASSWORD` reçue dans Mailpit. Les messages ont été vérifiés par l'API locale sans journaliser leur contenu ni leurs liens.

Le HTTP 403 des rôles provient de la lecture préalable des rôles realm (`GET /admin/realms/ard-al-khair/roles/{code}`), refusée au compte technique. L'adaptateur de production utilise cette lecture pour obtenir l'identifiant du rôle. `view-realm` est le candidat minimal restant, mais n'a pas été attribué sans autorisation explicite; `adminPermissionsEnabled` reste inchangé à `false`.

L'autorisation groupée du 5 décembre 2026 a permis l'attribution temporaire de `view-realm`. Le nouveau jeton contient `view-realm`, `manage-users`, `view-users`, `query-users` et `kc-admin-api`. Les lectures `GET /roles/{code}` sont maintenant HTTP 200. Sur des comptes de test dédiés, attribution et retrait de `AGRICULTEUR`, `CONSEILLER_AGRICOLE` et `ADMINISTRATEUR` ont réussi; les comptes ont été supprimés après les essais.

## Validation Windows du 5 décembre 2026

La validation Windows rapporte `clean verify` réussi, Surefire `52/52`, Failsafe `13/13`, soit `65/65`, ArchUnit `5/5`, Testcontainers et huit migrations Flyway réussis. Le rapport JaCoCo réellement généré (`54` classes) donne : domaine `97,30 %` lignes, application `61,05 %`, global `63,21 %`. Les objectifs application `>=85 %` et global `>=80 %` ne sont donc pas atteints, malgré la réussite des tests.

### Résultat Windows final faisant foi

La dernière exécution Windows a produit 20 rapports Surefire (`73` tests) et 4 rapports Failsafe (`13` tests), soit `86` tests exécutés, `86` réussis, `0` échec, `0` erreur et `0` ignoré. JaCoCo cumulé sur 54 classes : domaine `97,30 %` lignes, application `96,84 %`, global `83,20 %`. Les trois seuils sont PASS.

Après ajout de six scénarios ciblés à `ServiceAdministrationComptesTest`, Surefire local atteint `58/58 PASS`. Le classement JaCoCo prioritaire reste : `KeycloakIdentitesAdapter` (7 %), `CompteProblemHandler` (7,1 %), `AdministrationComptesJpa` (9,1 %), `ReconciliationWorker` (27,6 %), puis les contrôleurs d'administration. Ces classes nécessitent principalement des tests d'intégration Keycloak/PostgreSQL et des tests HTTP Spring; elles ne doivent pas être couvertes par des tests artificiels.

La validation Windows complète du 5 décembre 2026 rapporte `65/65 PASS` (Surefire 58, Failsafe 13), sans échec ni test ignoré. La couverture cumulée mesurée est : domaine 97,30 % lignes, application 91,58 %, global 68,88 %. Il manque exactement 57 lignes couvertes supplémentaires pour atteindre 80 % global sur les 511 lignes instrumentées (`352` couvertes, `159` manquées). Les preuves disponibles avant toute nouvelle exécution sont archivées dans `docs/validation/evidence/windows-20261205-190238`.

`Finalize-AccessService.ps1` a été corrigé pour sonder successivement `docker_engine` et `dockerDesktopLinuxEngine`, respecter `DOCKER_HOST`, utiliser `-pl services/access-service -am` via le dépôt Maven isolé et lire directement `jacoco.csv`. La validation de déploiement doit distinguer le succès Windows rapporté de l'exécution Codex, où le socket Docker reste refusé.

La validation complète Maven a été relancée avec Java 21 : Surefire 52/52 PASS, mais Failsafe a trois erreurs d'initialisation Testcontainers dues à l'accès refusé au named pipe Docker (`AccessDeniedException: \\.\pipe\docker_engine`). Aucun test n'a été ignoré.
