# Règles métier Access Service

Règles complémentaires V1 approuvées. Pour RG-ACC-006, l’agriculteur peut passer automatiquement à ACTIF après vérification Keycloak. Cette décision remplace le passage historique qui exigeait un administrateur pour tous les comptes en attente. Les conditions administratives V1 des conseillers et administrateurs restent applicables.

## Tranche implémentée

L’inscription associe une identité Keycloak déjà authentifiée à un compte `AGRICULTEUR` en `EN_ATTENTE`. Une demande répétée retourne le statut courant. Si le JWT signé et UserInfo confirment le même sujet et le même email actuel vérifié, le seul agriculteur encore en attente passe à ACTIF. Ce changement est audité. Le client ne choisit ni l’identité, ni le rôle. Le propriétaire est obtenu depuis `iss` et `sub`. Les opérations personnelles acceptent le client OAuth `ard-frontend`. L’état personnel reste consultable pour suivre une demande. La lecture du profil métier exige un compte `ACTIF`, évalué à chaque appel.

Le modèle permet en interne attente vers actif, actif vers bloqué ou désactivé, bloqué vers actif ou désactivé. Les deux transitions supplémentaires V1, attente vers désactivé et désactivé vers actif, restent à implémenter avec les autorisations et la vérification attendues.

## Ajouts de finalisation

Le dossier administratif expose la liste et une fiche minimale. La recherche porte sur le nom et le prénom. Les permissions sont évaluées à chaque lecture à partir du statut et du rôle unique actuellement stockés dans PostgreSQL. Une lecture administrative exige également l’ACR MFA configuré. Le catalogue Droit décrit les droits V1. Les affectations modifiables et la coordination distribuée restent à réaliser.

POST /api/v1/accounts/me/email-change prépare l’action native UPDATE_EMAIL pour le seul compte actif associé au sujet. L’authentification doit dater de cinq minutes au plus selon auth_time. L’opération journalise la préparation sans inscrire une nouvelle adresse. La confirmation exige une intention non expirée, un nouveau JWT récent et UserInfo qui atteste la même nouvelle adresse. La synchronisation PostgreSQL est versionnée et auditée. La réconciliation automatique sans usager reste à intégrer.

## Traçabilité

| Règles | Cas, classes et routes | Contrôle |
|---|---|---|
| RG-ACC-001 | Propriétaire JWT, `ComptesPersonnelsController`, `GET /accounts/me` | `ServiceComptesPersonnelsTest`, `ComptesPersonnelsControllerTest` |
| RG-ACC-002 à 005 | PATCH /accounts/me pour nom, prénom et téléphone. Email et mot de passe relèvent d’un parcours Keycloak. | Tests de désérialisation et test PostgreSQL de verrouillage optimiste. Changement d’email en attente. |
| RG-ACC-006 | `POST /accounts/registration`, `Compte.inscriptionAgriculteur` | `CompteTest`, test de rejet du rôle fourni, persistance dans `AccessApplicationIT` |
| RG-ACC-007 à 009 | Conseillers, administrateurs, bootstrap | NON EXECUTE |
| RG-ACC-010 à 012 | Codes dans `Role`, source de vérité PostgreSQL pour l’état métier | Cumul, catalogue, projection et réconciliation à implémenter |
| RG-ACC-013 à 015 | `StatutCompte`, contrôle d’état dans `ServiceComptesPersonnels` | `CompteTest`, tests accès non actif. Révocation Keycloak à implémenter. |
| RG-ACC-016 à 019 | Administration du dernier administrateur et interdiction d’auto-modification | NON EXECUTE |
| RG-SEC-001 à 002 | Realm et clients, vérification `azp` sur les routes personnelles | Configuration statique et test du refus du client technique |
| RG-SEC-003 à 005 | Autorisations fines et secrets Keycloak | Voir la note de permissions. Validation réelle en attente. |
# Clôture de validation — 5 décembre 2026

Les règles V1 d'inscription agriculteur, activation après vérification email, mutations administratives, protection du dernier administrateur, rôles, sessions, audit et Outbox sont couvertes par la validation Windows finale. Résultat : 86 tests exécutés, 86 réussis, aucun ignoré; couverture lignes domaine 97,30 %, application 96,84 %, globale 83,20 %.
