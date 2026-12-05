# Traçabilité UML — Access Service

Référence utilisée : le diagramme de classes Access Service versionné dans `docs/architecture/access-service-class-diagram.puml` et les éléments UML globaux fournis par l'équipe. Les éléments globaux non présents comme fichier dans le dépôt sont signalés comme `NON EXECUTE` plutôt que supposés conformes.

| Élément UML | Règle / adaptation | Implémentation Java | REST / permission | Test / résultat |
|---|---|---|---|---|
| Compte | Identité immuable `(issuer, subject)`, UUID technique, statut et version | `Compte`, `IdentiteKeycloak`, `CompteEntity`, `CompteRepository` | `/api/v1/accounts/me`, `/registration`; `PROFILE_READ_SELF`, `PROFILE_UPDATE_SELF` | Domaine, contrôleurs et JWT de test : PASS ; parcours réel à rejouer Windows |
| Role | Trois codes stables, rôle d'inscription fixé serveur | `Role`, `Droit`, `ServiceComptesPersonnels`, `ServiceAdministrationComptes` | `/accounts/{id}/roles/{role}` ; `ROLE_ASSIGN`, `ROLE_REVOKE` | Tests service/contrôleur : PASS ; Keycloak réel : NON EXECUTE |
| Droit | Catalogue local, droits personnels pour compte actif, droits admin pour administrateur | `Droit`, `autorisePour`, `AdministrationComptesJpa` | consultation administration ; permissions évaluées PostgreSQL | Tests d'autorisation : PASS ; JWT réel insuffisant : à exécuter Windows |
| Session | Sessions détenues par Keycloak, aucun token en PostgreSQL | `SessionsComptes`, `ServiceSessionsComptes`, `KeycloakIdentitesAdapter` | `/accounts/me/sessions`, révocation administrative | Tests unitaires : PASS ; Keycloak réel : NON EXECUTE |
| Statut / EtatCompte | `EN_ATTENTE`, `ACTIF`, `BLOQUE`, `DESACTIVE`, transitions contrôlées | `StatutCompte`, `Compte.changerStatut`, migration V5 | activation/blocage/désactivation/réactivation | Domaine et garde SQL : PASS ; séquence réelle : à exécuter Windows |
| Authentification | OIDC Keycloak, signature/issuer/audience/expiration, PKCE S256 | Spring Security Resource Server, `SecurityConfiguration`, validateur PowerShell | client `ard-frontend`, Direct Access Grants désactivé | JWT JWKS de test : PASS ; parcours navigateur réel : PASS rapporté Windows |
| Inscription | Un compte Keycloak n'est pas automatiquement un compte métier ; inscription idempotente puis activation après email vérifié | `ComptesPersonnelsController`, `ServiceComptesPersonnels`, `StockageComptesJpa` | `POST /api/v1/accounts/registration` ou `/register` | Le validateur appelle désormais registration avant `/me/status`; preuve Windows à rejouer |
| Gestion des rôles | Auto-attribution et auto-révocation interdites ; administration MFA | `AdministrationMutationController`, `ServiceAdministrationComptes` | endpoints admin conditionnés au bean et `acr` MFA | Tests contrôleur : PASS ; permissions Keycloak réelles : NON EXECUTE |
| Validation comptes | Email attesté via JWT + UserInfo ; compte actif requis pour profil | `VerificationEmailCourant`, `CompteRepository`, V7 | `/me/status`, `/me`, email-change | Tests email/JWT : PASS ; Mailpit réel : à exécuter Windows |
| Audit | Actions métier et corrélation en PostgreSQL | migrations V3/V5/V6/V7/V8, requêtes repository | aucune exposition de secret | tests SQL/Outbox : PASS local ; audit réel : à exécuter Windows |

## Adaptations UML documentées

- `keycloakId` est représenté par `IdentiteKeycloak.subject` et est toujours associé à l'`issuer`; l'UUID de `Compte` reste la clé technique locale.
- `Session` est une projection logique : les sessions et leur révocation restent dans Keycloak. Access Service ne stocke ni tokens ni mots de passe.
- `Droit` et les affectations sont évalués côté PostgreSQL pour empêcher qu'un claim JWT ancien contourne un statut `BLOQUE` ou `DESACTIVE`.
- L'inscription publique fixe `AGRICULTEUR`. Après vérification de l'adresse électronique, l'agriculteur peut devenir `ACTIF` sans approbation administrative supplémentaire, conformément à RG-ACC-006.
- Le diagramme global peut représenter une relation multirôle ; l'implémentation V1 conserve un rôle courant par compte. Toute évolution vers plusieurs rôles nécessite une décision et une migration explicites.
- La protection du dernier administrateur est portée par le verrou/trigger PostgreSQL V5 et doit être confirmée avec deux transactions PostgreSQL réelles.

## Résultats d'audit

Le 404 observé par l'ancien validateur ne provenait pas d'une route absente : `GET /api/v1/accounts/me/status` est déclaré dans OpenAPI et dans `ComptesPersonnelsController`. Il résultait du fait que le sujet Keycloak existait sans ligne correspondante dans `access_account`. Le validateur est corrigé pour appeler d'abord l'inscription idempotente. Si cette inscription échoue, le script conserve l'échec et n'enregistre pas artificiellement le contrôle comme réussi.

La disponibilité des contrôleurs administratifs et de sessions reste conditionnée à la présence des adaptateurs Keycloak, eux-mêmes activés lorsque le secret du client backend est configuré. Cette condition est volontaire et documentée ; elle doit être prouvée avec le profil Docker réel.

## Mise à jour de clôture Windows

Les statuts `NON EXECUTE` historiques ci-dessus sont supersédés par la validation Windows du 5 décembre 2026 : OIDC PKCE, inscription/activation, rôles, sessions, SMTP/Mailpit, PostgreSQL, Outbox, réconciliation, sécurité et contrôleurs Spring Boot ont été exécutés dans `clean verify` et les scénarios fonctionnels associés. Preuves : 73 rapports Surefire, 13 rapports Failsafe et `docs/validation/evidence/final-20261205-194849`.
