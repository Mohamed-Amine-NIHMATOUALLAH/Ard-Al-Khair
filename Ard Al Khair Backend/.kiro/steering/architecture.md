# ARD AL KHAIR â€” Architecture

## Ports des services
| Service | Port hÃ´te |
|---|---|
| Angular (frontend) | 4200 |
| Config Server | 8888 |
| Eureka Discovery Server | 8761 |
| API Gateway | 8080 |
| Access Service | 8081 |
| Parcel Service | 8082 |
| Sensor Service | 8083 |
| Disease Service | 8084 |
| Irrigation Service | 8085 |
| Notification Service | 8086 |
| History Service | 8087 |
| Keycloak | 9090 (hÃ´te) / 8080 (conteneur) |
| PostgreSQL | 5432 |
| Disease AI Service | 8001 |
| Irrigation AI Service | 8002 |

## Flux d'infrastructure
```
Angular (4200)
  â†’ API Gateway (8080)       â† OAuth2 JWT signÃ© par Keycloak
      â†’ Access Service (8081) â† Keycloak (9090) pour OIDC/JWKS
      â†’ [futurs services]

Config Server (8888)         â† clients: discovery-server, api-gateway, access-service
Eureka Discovery (8761)      â† enregistrement: access-service, api-gateway
PostgreSQL (5432)            â† bases sÃ©parÃ©es par service: ard_access_db, keycloak_db
```

## Principes architecturaux
- Gateway = seul point d'entrÃ©e des API mÃ©tier. Ne jamais exposer les ports de services en production.
- Config Server distribue uniquement les propriÃ©tÃ©s non secrÃ¨tes (shutdown, lifecycle, logging). Les secrets passent par des variables d'environnement ou Docker secrets.
- Discovery Server ne s'auto-enregistre pas. `register-with-eureka: false`.
- Gateway ne publie pas automatiquement les services Eureka (`discovery.locator.enabled: false`).
- Les services mÃ©tier conservent leurs propres contrÃ´les d'autorisation. Gateway ne remplace pas Access Service.
- Architecture hexagonale (domain / application / infrastructure) pour les services mÃ©tier.
- Les composants techniques (Config, Discovery, Gateway) n'ont pas de couche mÃ©tier ni de base de donnÃ©es.

## SÃ©curitÃ©
- Realm Keycloak : `ard-al-khair`
- Client frontend : `ard-frontend`
- Client Access Service : `ard-access-service`
- Issuer public : `http://localhost:9090/realms/ard-al-khair`
- Issuer interne Docker : `http://keycloak:8080/realms/ard-al-khair` (JWKS uniquement)
- Audience JWT : `ard-access-service`
- Politique Gateway : refus par dÃ©faut sur toute route non explicitement dÃ©finie.

## RÃ©seau Docker
- RÃ©seau interne : `backend` (bridge)
- Seuls les ports nÃ©cessaires sont exposÃ©s sur `127.0.0.1` en dÃ©veloppement local.
- Les services internes communiquent par leurs noms de conteneur (`keycloak:8080`, `config-server:8888`, etc.).
