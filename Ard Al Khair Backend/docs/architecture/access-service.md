# Access Service

Le domaine Java porte le compte et ses transitions. Les ports de l’application relient les cas d’usage à un adaptateur JPA, derrière un contrat HTTP qui expose des DTO. Flyway V2 ajoute la table `access_account` avec clé UUID, identité unique `(issuer, keycloak_id)`, rôle et statut contraints, timestamps UTC et colonne de version. L’inscription effectue une insertion atomique en conflit ignoré puis relit dans la même transaction READ COMMITTED. Un compte existant garde son identité, son état et son rôle. Les API de mise à jour restent **A VALIDER** et devront utiliser la version pour le contrôle optimiste de concurrence.

## Inscription

```mermaid
sequenceDiagram
    participant Client
    participant API as Access Service
    participant SQL as PostgreSQL
    Client->>API: POST /api/v1/accounts/registration avec JWT
    API->>API: Valider le JWT et le client OAuth
    API->>SQL: Insérer en attente si l’identité est inconnue
    API->>SQL: Lire l’état du compte
    API-->>Client: 200 et statut
```

## Accès au profil

```mermaid
sequenceDiagram
    participant Client
    participant API as Access Service
    participant SQL as PostgreSQL
    Client->>API: GET /api/v1/accounts/me avec JWT
    API->>SQL: Lire le compte pour iss et sub
    alt Compte actif
        API-->>Client: 200 et profil
    else Compte absent ou non actif
        API-->>Client: 403 Problem Details
    end
```

Pour la validation locale, utiliser `docs/validation/Validate-AccessService.ps1` dans Windows PowerShell avec Docker Desktop et le fichier local d’environnement. Le script conserve les volumes et exécute Maven avec Testcontainers. La validation du parcours navigateur et des permissions du compte de service est à reprendre après approbation.
