# Spring Cloud Infrastructure V1.0.0 — Exigences

## Périmètre
Trois composants d'infrastructure Spring Cloud :
1. **Config Server** (port 8888) — distribution centralisée des configurations.
2. **Eureka Discovery Server** (port 8761) — registre et découverte des services.
3. **API Gateway** (port 8080) — point d'entrée sécurisé des API.

## Exigences fonctionnelles

### Config Server
- REQ-CS-01 : Distribuer les configurations des applications `access-service`, `discovery-server` et `api-gateway`.
- REQ-CS-02 : Supporter les profils `default`, `local`, `docker`, `cloud`, `dev`, `test`, `prod`.
- REQ-CS-03 : Distribuer uniquement les propriétés de la liste autorisée (server.shutdown, lifecycle, logging).
- REQ-CS-04 : Exiger HTTP Basic (`CONFIG_CLIENT` role) pour toute lecture de configuration.
- REQ-CS-05 : Retourner 404 pour une application ou un profil inconnu.
- REQ-CS-06 : Exposer `/actuator/health` anonymement pour les sondes.
- REQ-CS-07 : Refuser tout accès aux endpoints sensibles (actuator sauf health, internal-config, encrypt, decrypt).
- REQ-CS-08 : Démarrer correctement en conteneur Docker avec les variables d'environnement requises.

### Discovery Server
- REQ-DS-01 : Fonctionner en mode standalone sans auto-enregistrement.
- REQ-DS-02 : Enregistrer, renouveler et supprimer les instances clientes.
- REQ-DS-03 : Exiger HTTP Basic (`DISCOVERY` role) pour toutes les opérations Eureka et le dashboard.
- REQ-DS-04 : Exposer liveness et readiness probes publiquement.
- REQ-DS-05 : Refuser les requêtes de peer replication.
- REQ-DS-06 : Exposer le dashboard (GET `/`) avec authentification uniquement.
- REQ-DS-07 : Démarrer correctement en conteneur Docker.

### API Gateway
- REQ-GW-01 : Router vers Access Service via Eureka (lb://access-service) pour les routes définies.
- REQ-GW-02 : Valider les JWT (signature RS256, issuer, audience ard-access-service, expiration, exp présent).
- REQ-GW-03 : Refuser les requêtes non authentifiées sur les routes protégées (401).
- REQ-GW-04 : Refuser les routes non définies (403/404).
- REQ-GW-05 : Appliquer un rate limit global (token bucket).
- REQ-GW-06 : Propager le Bearer token et X-Correlation-ID vers les services en aval.
- REQ-GW-07 : Configurer le CORS pour les origines explicitement listées.
- REQ-GW-08 : Retourner 503 si aucune instance Access Service n'est disponible.
- REQ-GW-09 : Retourner 504 sur timeout, 502 sur connexion brisée.
- REQ-GW-10 : Refuser les requêtes vers les endpoints techniques même avec un JWT valide.
- REQ-GW-11 : Démarrer correctement en conteneur Docker.

## Exigences de qualité
- REQ-Q-01 : Config Server ≥ 8 tests Surefire.
- REQ-Q-02 : Discovery Server ≥ 4 tests Surefire.
- REQ-Q-03 : API Gateway ≥ 17 tests Surefire.
- REQ-Q-04 : Couverture lignes Config Server ≥ 80 %.
- REQ-Q-05 : Couverture lignes Discovery Server ≥ 80 %.
- REQ-Q-06 : Couverture lignes API Gateway ≥ 80 %.
- REQ-Q-07 : Access Service — 86 tests minimum (73 Surefire + 13 Failsafe), seuils domaine 90 %, application 85 %, global 80 %.
- REQ-Q-08 : BUILD SUCCESS sur `clean verify` pour les trois modules.
- REQ-Q-09 : Images Docker buildables et healthchecks opérationnels.
