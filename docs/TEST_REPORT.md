# Rapport de Tests & Validation — ARD AL KHAIR

## Reprise de finalisation — 20 décembre 2026

- `JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./mvnw -pl services/sensor-service,services/api-gateway -am test --no-transfer-progress -q` : **31 PASS, 0 FAIL, 0 ERROR, 0 SKIPPED** d'après les rapports Surefire. Trois nouveaux tests vérifient la transmission du JWT au service Parcelles et le refus de la création sur une parcelle inaccessible; un nouveau test vérifie l'association puis la désassociation d'un capteur.
- `ngc -p tsconfig.json --noEmit` : **PASS** après modification des pages Capteurs, Supervision, Mesures et de la route Historique.
- `node tests/soil-contract.cjs` : **PASS**.
- `npm run build` : **FAIL environnement** deux fois (processus Node arrêté par SIGABRT/SIGSEGV, codes 134 et 139; rapports de crash macOS). La compilation complète de production n'est donc pas validée dans cette reprise.
- Les sept scripts CJS nécessitant un navigateur, les tests pytest, les parcours E2E, l'isolation entre deux comptes et la persistance après redémarrage : **NOT RUN** dans cette reprise. L'installation de `playwright` est faite, mais ne vaut pas exécution.
- Le service Capteurs et le Gateway ont été compilés localement par Maven. Les images Docker sont en construction; un contrôle navigateur du nouveau parcours reste requis.

Date : 19 décembre 2026  
Environnement testé : Stack Docker Compose complète sur Colima (17 conteneurs) + Frontend Angular dev & prod (`21.2.26`).

---

## 1. Compilations & Tests Backend (Maven + Java 21)

- `./mvnw test -fn --no-transfer-progress` (JDK 21.0.6) : **10/11 modules** (`access-service`, `sensor-service`, `dashboard-service`, `irrigation-service`, `notification-service`, `disease-service`, `history-service`, `config-server`, `discovery-server`, `api-gateway`) — **SUCCÈS** (dont `GatewayHttpTest` 19/19, `AccessRequestFilterTest` 1/1).
- `./mvnw test -pl services/parcel-service` avec `DOCKER_HOST=unix:///Users/abdooelk/.colima/default/docker.sock` (Testcontainers PostgreSQL 17.12 + Flyway V1–V7 + ArchUnit) : **29/29 tests réussis, 0 échec**.

## 2. Compilation Frontend (Angular 21.2.26)

- `npm run build` (mode production) après les dernières modifications : **SUCCÈS** en `24.860 s`, 0 erreur TypeScript/template (`Initial total: 962.58 kB` brut / `191.96 kB` transféré, 35+ lazy chunks).
- `node tests/soil-contract.cjs` : **SUCCÈS** (`Contrat, plages et historique agronomique vérifiés.`).
- Note : Les 7 autres scripts `tests/*.cjs` nécessitent le paquet npm `playwright` (absent de `package.json`) ; ils ont été remplacés par une exécution E2E complète dans le navigateur réel.

## 3. Validation des Moteurs IA

- **`disease-ai-service` (`V7.6-E3`)** :
  - `GET /health` -> `200 OK` (`model_loaded: true`, `mode: "supervised"`).
  - `POST /api/v1/predict` avec `feuillage-tomate.jpg` (`Tomato`) -> `200 OK`, Top 3 (`Tomato___healthy`: `0.9906`, `Tomato___Septoria_leaf_spot`: `0.0050`, `Tomato___Early_blight`: `0.0023`), `abstention: true`, `verification_humaine_requise: true`, traçabilité `image_sha256` + `modele_sha256`.
- **`irrigation-engine` (`TimesFM 2.5-200M` / `a07.v1`)** :
  - `GET /irrigation/health` -> `200 OK` (`status: "healthy"`, `scientific_software_ready: true`, `integration_ready: true`).
  - `GET /irrigation/model-info` -> `200 OK` (`google/timesfm-2.5-200m-pytorch`, `horizons_hours: [24, 48, 72]`, `weights_available_locally: true`).

## 4. Scénarios End-to-End (Navigateur réel + API)

| Scénario | Parcours exécuté | Résultat réel | Erreurs console |
|---|---|---|---|
| **A — Authentification** | Inscription Keycloak (`e2e-audit-20261219`) -> Connexion -> `/tableau-de-bord` -> `/profil` -> Déconnexion (`Se déconnecter`) -> redirection `/accueil` -> accès `/tableau-de-bord` bloqué | **PASS** | 0 |
| **B — Gestion agricole** | Création parcelle `Parcelle Audit E2E` (`POST /api/v1/parcels` `201`) -> Agronomie (`PATCH .../agronomy` `200`) -> Rechargement -> Édition (`PUT` `200`) | **PASS** (capteurs UI non implémentée, cf. `KNOWN_LIMITATIONS.md`) | 0 |
| **C — Météo & Irrigation** | `/meteo` (`200 OK`, conditions `13.2 °C` + 5 jours de prévisions ECMWF IFS) -> `/irrigation` (`POST .../calculations/automatic` `202 Accepted` -> abstention supervisée par manque de données SMAP/capteurs locaux) | **PASS** | 0 |
| **D — Diagnostic maladies & PDF** | `/diagnostic` -> upload `feuillage-tomate.jpg` (`Tomato`) -> `POST /api/v1/disease/predictions` `201` (`V7.6-E3`, `99.1 %`, Top 3, abstention supervisée) -> `POST /api/v1/history/reports/disease` `201` -> téléchargement `disease-report.pdf` (`108 124` octets) -> `/diagnostics` & `/rapports` & `/historique-activites` | **PASS** | 0 |
| **E — Sécurité** | Appels anonymes et JWT invalides sur 8 routes `/api/v1/**` -> `401` ; endpoints internes (`/actuator/prometheus`, `/eureka/apps`, `/internal/config`, `/v3/api-docs`, `/swagger-ui.html`) bloqués (`401`) ; `./test-auth-flow.sh` | **PASS** | — |
| **F/G — Résilience & Persistance** | Rebuild + redémarrage complet de `parcel-service` -> `Parcelle Audit E2E` (`5ae08d89-7407-4707-81fa-795743a49d39`) vérifiée intacte en base PostgreSQL `ard_parcel_db` et via l'UI | **PASS** | 0 |
| **Responsive Mobile** | `/accueil` en `390x844` -> largeur `390px`, 0 débordement horizontal | **PASS** | 0 |
