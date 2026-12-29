# Audit Final — ARD AL KHAIR

Date : 19 décembre 2026  
Périmètre : Frontend Angular (`21.2.26`), Backend Spring Boot (`4.2.0` / Java 21 / Spring Cloud `2026.0.0`), Infrastructure Docker Compose (Colima), Keycloak `26.8.2`, PostgreSQL `17.12`, RabbitMQ `4.1`, Moteurs IA Python/FastAPI (`irrigation-engine`, `disease-ai-service` `V7.6-E3`, `crop-engine`).

---

## 1. Inventaire des composants audités

- **Infrastructure** : PostgreSQL 17.12 (8 bases isolées), RabbitMQ 4.1 (vhost `/ard-irrigation`), Keycloak 26.8.2 (`ard-al-khair` realm).
- **Backend Spring Boot (11 modules Maven)** : `config-server`, `discovery-server`, `api-gateway`, `access-service`, `parcel-service`, `sensor-service`, `dashboard-service`, `irrigation-service`, `disease-service`, `notification-service`, `history-service`.
- **Moteurs IA (3 services Python)** :
  - `irrigation-engine` (FastAPI + TimesFM 2.5-200M + moteur agronomique A07/A08, worker AMQP).
  - `disease-ai-service` (FastAPI + EfficientNetB0 `V7.6-E3`, 38 classes / 14 cultures, mode supervisé).
  - `crop-engine` (moteur agronomique de recommandation de cultures).
- **Frontend Angular 21** : Application standalone avec lazy-loading, OIDC PKCE (`ard-frontend`), Proxy `/api/v1/**`.

---

## 2. Problèmes détectés, causes racines et corrections

### Priorité P0 (Critique)

| # | Problème | Cause racine | Correction appliquée | Statut |
|---|---|---|---|---|
| P0-1 | Échec de déconnexion Keycloak (`HTTP 400 — L'URI de redirection est invalide`) et session conservée | `post.logout.redirect.uris` absent de la configuration client `ard-frontend` dans Keycloak et `id_token_hint` non envoyé par `OidcAuthService.logout()` | Ajout de `"post.logout.redirect.uris": "http://localhost:4200##http://localhost:4200/*"` dans `ard-al-khair-realm.json` et Keycloak live ; stockage et envoi de `id_token_hint` dans `oidc-auth.service.ts` | Corrigé & vérifié |
| P0-2 | Météo `/meteo` et calcul d'irrigation `/irrigation` en `HTTP 503` (`Source météo indisponible`) | `ParcelInsightsService.weather()` interrogeait uniquement le dernier cycle ECMWF IFS de 6h (`18:00Z`), non encore publié sur `single-runs-api.open-meteo.com` (HTTP 400) | Ajout d'un repli automatique sur le cycle précédent (`issueAt - 6h`, ex. `12:00Z`) en cas de 400 Open-Meteo dans `ParcelInsightsService.java` | Corrigé & vérifié |
| P0-3 | Redirection `/503` lors du premier callback OIDC après inscription | Timeout client de `7000 ms` dans `SessionContext.load()` dépassé lors du premier appel cold-start à travers `api-gateway` (`7052 ms`) | Passage du timeout `SessionContext.load()` à `15000 ms` | Corrigé |

### Priorité P1 (Majeur)

| # | Problème | Cause racine | Correction appliquée | Statut |
|---|---|---|---|---|
| P1-1 | Erreur JS `TypeError: Cannot read properties of undefined (reading 'time')` sur `/meteo` et `/tableau-de-bord` | `ParcelInsightsService` retourne la série `hourly` ECMWF IFS alors que `WeatherLiveComponent` et `TableauDeBordComponent` lisaient uniquement `data.current` et `data.daily` | Création du helper `extractCurrentWeather()` dans `parcel-insights-api.service.ts` et agrégation journalière de `hourly` dans `weather-live.component.ts` | Corrigé & vérifié |
| P1-2 | Tests `parcel-service` en échec dans l'environnement Colima | Testcontainers ne détectait pas le socket Colima par défaut sans `DOCKER_HOST` | Exécution validée avec `DOCKER_HOST=unix:///Users/abdooelk/.colima/default/docker.sock` (29/29 tests réussis) | Vérifié |
| P1-3 | Script `scripts/start-local-app.sh` incomplet | Omission des profils `--profile access` et des services `disease-ai-service` / `disease-service` | Ajout de `--profile access` et du démarrage/healthcheck de `disease-ai-service` et `disease-service` dans `scripts/start-local-app.sh` | Corrigé |

### Priorité P2 (Moyen)

| # | Problème | Cause racine | Correction appliquée | Statut |
|---|---|---|---|---|
| P2-1 | Libellés bruts PlantVillage dans le sélecteur `Culture` de `/diagnostic` (`Cherry_(including_sour)`, `Corn_(maize)`, `Pepper,_bell`) | Affichage direct des clés du modèle sans table de correspondance française | Ajout de `cultureLabels` et `cultureLabel()` dans `screen.component.ts` et `screen.component.html` tout en conservant les valeurs exactes du contrat IA | Corrigé & vérifié |
| P2-2 | Absence de healthchecks Docker sur `crop-engine`, `disease-service` et `history-service` | Définitions manquantes dans `Ard Al Khair Backend/compose.yml` | Ajout des `healthcheck` dans `compose.yml` | Corrigé |
| P2-3 | Concaténation visuelle dans `/historique-activites` et `/rapports` (`PARCEL_CREATEDACTIVE`, `disease-report.pdfDiagnostic`) | Absence d'espace/séparateur avant `<span>` dans `additional-page.component.html` | Ajout du séparateur ` · ` dans `additional-page.component.html` | Corrigé & vérifié |

### Priorité P3 (Mineur / Limitations documentées)

| # | Observation | Nature | Statut |
|---|---|---|---|
| P3-1 | Aucune UI frontend pour créer/associer un capteur physique à une parcelle (`/capteurs` et `/supervision` affichent des vues simulées ; l'API `/api/v1/sensors` existe côté backend) | Fonctionnalité UI non implémentée | Documenté dans `KNOWN_LIMITATIONS.md` |
| P3-2 | `/exploitations`, `/cultures`, `/interventions`, `/mesures` affichent des jeux de démonstration statiques | Vues de démonstration | Documenté dans `KNOWN_LIMITATIONS.md` |
| P3-3 | Absence de carte géographique interactive sur `/parcelles` | Vue tabulaire + détail | Documenté dans `KNOWN_LIMITATIONS.md` |
