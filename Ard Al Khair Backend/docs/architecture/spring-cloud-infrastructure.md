# Infrastructure Spring Cloud

## Architecture

~~~mermaid
flowchart LR
    Client -->|HTTPS en déploiement| Gateway["Gateway :8080"]
    Client <-->|OIDC| Keycloak
    Gateway -->|JWT transmis| Access["Access :8081"]
    Gateway -->|Découverte| Eureka["Eureka :8761"]
    Access -->|Bail et heartbeats| Eureka
    Gateway & Access & Eureka -->|Configuration au démarrage| Config["Config :8888"]
    Gateway & Access -->|JWKS| Keycloak
    Access -->|JDBC| Postgres
    Keycloak -->|JDBC| Postgres
~~~

## Démarrage

~~~mermaid
flowchart LR
    Postgres --> Keycloak --> Config --> Eureka --> Access --> Gateway
~~~

Config peut démarrer seul. Dans la composition intégrée, le graphe impose la séquence ci-dessus. Les clients exigent une configuration accessible au démarrage. Si Config est ensuite indisponible, un service en cours conserve la dernière configuration chargée jusqu’à son redémarrage. Eureka ne dépend jamais d’un client qui s’enregistre.

## Communication

~~~mermaid
sequenceDiagram
    participant UI as Client
    participant K as Keycloak
    participant G as Gateway
    participant E as Eureka
    participant A as Access Service
    UI->>K: Connexion et obtention du JWT
    UI->>G: Requête versionnée avec Bearer
    G->>G: Vérifier signature, émetteur, audience, durée
    G->>E: Actualiser le cache des instances
    G->>A: Acheminer avec Bearer et identifiant de corrélation
    A->>A: Valider le JWT et appliquer les règles du compte
    A-->>UI: Réponse via Gateway
~~~

## Routes et droits

| Route | Contrôle Gateway | Contrôle Access |
|---|---|---|
| GET /actuator/health | Ouvert, état minimal et local à Gateway | S.O. |
| POST /api/v1/accounts/{registration,register} | JWT Keycloak | Identité du client frontend et email vérifié. Aucune inscription préalable dans Access n’est requise. |
| /api/v1/accounts/me et actions associées | JWT Keycloak | Règles applicables au compte et à l’action. |
| Lecture ou gestion des comptes, rôles, permissions | JWT Keycloak | Autorisation métier et MFA pour les opérations qui l’exigent. |
| Swagger, Prometheus, administration Actuator et Eureka | Aucun transfert | S.O. |

La matrice exacte des méthodes et chemins se trouve dans AccessRoutes.java et dans le contrat OpenAPI Access. L’obtention du JWT se fait directement sur Keycloak. Gateway transmet ce JWT à Access pour la création du compte métier.

Gateway renvoie 401 pour un JWT absent ou invalide sur l’API, 404 pour une route introuvable, 429 à saturation, 502 pour les erreurs de connexion reconnues, 503 lorsqu’aucune instance n’est résolue et 504 lorsque le délai downstream est dépassé. Access peut renvoyer 403 après application des contrôles métier. La limite locale est partagée par les routes Access dans chaque processus Gateway. Aucun stockage externe n’est requis.

## Compose et dépannage

Depuis le backend, renseigner dans le fichier local .env les variables listées dans .env.example. Employer des identifiants et mots de passe Eureka limités aux caractères alphanumériques et à -._~ pour pouvoir les utiliser directement dans l’URI.

~~~powershell
docker compose -f compose.yml -f compose.cloud.yml --profile cloud config --quiet
docker compose -f compose.yml -f compose.cloud.yml --profile cloud up -d --build --wait
docker compose -f compose.yml -f compose.cloud.yml --profile cloud ps
~~~

Gateway écoute sur 127.0.0.1:8080 côté hôte, Keycloak sur 127.0.0.1:9090. La publication PostgreSQL existante reste limitée à la boucle locale. Les ports Config, Eureka et Access restent dans le réseau Compose pour ce lancement. Utiliser le profil autonome existant comme alternative de démarrage.

~~~powershell
docker compose -f compose.yml --profile access up -d --build --wait
~~~

- **401 à l’import de configuration** Vérifier les credentials communs et le profil dev de Config. Pour Git, vérifier la branche ou la révision et les trois fichiers par service.
- **503 sur une route Access** Vérifier l’état readiness Eureka, puis l’enregistrement d’Access. Les caches du client et du répartiteur convergent après l’enregistrement. Après un arrêt brutal, l’auto-préservation peut retarder l’expiration.
- **401 avec un JWT Keycloak** Confirmer que iss vaut http://localhost:9090/realms/ard-al-khair et que aud contient ard-access-service. L’URL des clés pour les conteneurs est résolue sur keycloak:8080.
- **504** Examiner la durée de traitement Access et le délai configuré dans Gateway.
- **Docker inaccessible** Vérifier Docker Desktop et l’accès au moteur dans le PowerShell depuis lequel les validations sont lancées.

Pour valider sur Windows PowerShell 5.1, le script ci-dessous construit un instantané isolé, lance Maven et Docker et effectue des sondes HTTP. Préparer un compte agriculteur actif sur le realm local et un jeton expiré du même realm.

~~~powershell
$token = Read-Host 'JWT agriculteur actif' -AsSecureString
$expired = Read-Host 'JWT Keycloak expire' -AsSecureString
.\docs\validation\Validate-SpringCloudInfrastructure.ps1 -AccessToken $token -ExpiredToken $expired
~~~
