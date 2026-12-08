# API Gateway

La passerelle WebFlux écoute sur le port 8080. Elle résout `lb://access-service` dans Eureka et ne s’inscrit pas elle-même au registre. Le routage dynamique par nom de service est désactivé. Docker Compose attend les vérifications de santé de Config Server, Discovery Server et Access Service avant de démarrer la passerelle.

## Configuration

| Variable | Usage |
| --- | --- |
| `EUREKA_URL` | URL authentifiée du registre avec le suffixe `/eureka/`. Limiter sa diffusion aux clients Eureka. |
| `KEYCLOAK_ISSUER_URI` | Émetteur public du realm, identique à la claim `iss` émise par Keycloak. |
| `KEYCLOAK_JWK_SET_URI` | Point de lecture des clés publiques depuis la passerelle. Dans Docker, utiliser l’adresse interne de Keycloak. |
| `GATEWAY_CORS_ALLOWED_ORIGINS` | Liste d’origines HTTP(S) séparées par des virgules, sans chemin. Valeur locale par défaut `http://localhost:4200`. |
| `GATEWAY_REQUESTS_PER_SECOND` | Débit et capacité du seau de jetons par instance. Valeur par défaut 100. |
| `GATEWAY_CONNECT_TIMEOUT_MS` | Budget de connexion à Access Service. Valeur par défaut 1500 ms. |
| `GATEWAY_RESPONSE_TIMEOUT` | Budget de réponse downstream. Valeur par défaut 5 s. |
| `SPRING_CLOUD_CONFIG_ENABLED` | Activer le client de configuration centralisée. |
| `SPRING_CONFIG_IMPORT` | Import Config Server obligatoire avec `configserver:<URL>` en environnement intégré. |
| `SPRING_CLOUD_CONFIG_USERNAME`, `SPRING_CLOUD_CONFIG_PASSWORD` | Identifiants fournis par l’environnement. |

Configurer TLS au point d’entrée de production et contrôler l’accès au réseau entre la passerelle et Access Service. Le limiteur local protège Access Service après authentification. Toutes les routes utilisent un budget commun par instance, qui se remet à zéro au redémarrage. La limite cumulée augmente avec le nombre de réplicas. Sur un déploiement public, la protection avant authentification relève du point d’entrée.

## Routes et accès

Préfixe `/api/v1`.

| Méthode | Chemin | Contrôle |
| --- | --- | --- |
| POST | `/accounts/register`, `/accounts/registration` | JWT Keycloak. Access Service vérifie le client et l’email selon ADR-010 et applique le parcours d’inscription. |
| GET | `/accounts/me`, `/accounts/me/status`, `/accounts/me/sessions` | JWT et contrôles du compte et du statut dans Access Service. |
| PATCH | `/accounts/me` | JWT et autorisation Access Service. |
| POST | `/accounts/me/email-change`, `/accounts/me/email-change/confirm` | JWT et autorisation Access Service. |
| DELETE | `/accounts/me/sessions/{sessionId}` | JWT et contrôle du propriétaire dans Access Service. |
| GET | `/accounts`, `/accounts/{id}`, `/roles`, `/permissions` | JWT et droits de consultation d’Access Service. |
| POST | `/accounts/advisors`, `/accounts/administrators`, `/accounts/{id}/{activate,reactivate,unblock,block,disable}`, `/accounts/{id}/roles/{role}` | JWT et contrôles administratifs d’Access Service, dont MFA. |
| DELETE | `/accounts/{id}/roles`, `/accounts/{id}/sessions` | JWT et contrôles administratifs d’Access Service, dont MFA. |

L’inscription publique d’identité démarre dans Keycloak. Un utilisateur Keycloak sans compte applicatif utilise ensuite son JWT pour appeler la route d’inscription d’Access Service. La passerelle contrôle la signature RSA, l’émetteur, l’audience `ard-access-service` et l’échéance obligatoire, puis transmet le bearer au service qui contrôle de nouveau le JWT. `GET /actuator/health` ne renvoie que l’état de santé de la passerelle. Les accès Eureka, Swagger, internes et Actuator supplémentaires sont bloqués au niveau de la passerelle.

## Codes HTTP et diagnostic

| Code | Cas |
| --- | --- |
| 401 | JWT absent sur une route protégée, ou signature, émetteur, audience ou échéance invalides. |
| 403 | Origine CORS refusée, endpoint interne interdit ou décision d’autorisation d’Access Service. |
| 404 | Chemin API sans route ou ressource introuvable dans Access Service. |
| 429 | Budget de débit épuisé. L’en-tête `Retry-After` vaut 1 seconde. |
| 502 | Échec de la connexion ou fermeture prématurée de la connexion à une instance. |
| 503 | Aucune instance disponible dans Eureka, ou indisponibilité signalée par Access Service. |
| 504 | Délai de réponse dépassé. |

La passerelle valide ou génère `X-Correlation-ID`, le transmet au service cible et le renvoie au client. Elle journalise uniquement l’identifiant, la méthode, le statut et la durée de la requête. Vérifier d’abord le code HTTP et l’état des conteneurs, puis suivre l’identifiant dans les journaux.

## Validation locale

Avec Java 21, depuis la racine du backend sur Windows PowerShell.

```powershell
.\mvnw.cmd -B -ntp -pl services/api-gateway -am verify
```

Les tests HTTP démarrent la passerelle sur un port local temporaire, génèrent des JWT RSA et utilisent un serveur HTTP local pour les clés et le service cible. Le rapport JaCoCo est produit sous `target/site/jacoco`. Vérifier que les chemins d’authentification, de routage et d’erreur sont couverts. Le parcours Keycloak, Eureka et PostgreSQL réel relève du scénario d’intégration Docker.