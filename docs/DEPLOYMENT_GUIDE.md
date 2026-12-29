# Guide de Déploiement & Démarrage — ARD AL KHAIR

## 1. Prérequis système

- **macOS** (Apple Silicon / Intel) ou Linux
- **Docker** + **Docker Compose v2** (sur le Mac de validation : **Colima** avec 5 Go de RAM et 4 CPU, démarrage séquentiel)
- **Java 21** (`/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home`) pour les builds/tests Maven locaux
- **Node.js 20+** et **npm** pour le frontend Angular (`21.2.26`)

## 2. Configuration des variables d'environnement

1. Copier le modèle d'environnement backend si `.env` n'existe pas encore :
   ```bash
   cd "Ard Al Khair Backend"
   cp .env.example .env
   ```
2. Renseigner des mots de passe/secrets locaux valides dans `Ard Al Khair Backend/.env` (aucun secret n'est commité dans `.env.example`).
3. Vérifier la présence des assets IA locaux :
   - Irrigation TimesFM : `Ard Al Khair AI/irrigation-engine/assets/timesfm/` (`config.json`, `model.safetensors`) et `assets/protocols/protocol.json`
   - Maladies V7.6-E3 : `Ard Al Khair Backend/services/disease-ai-service/model/model.keras`

## 3. Démarrage complet en une commande (Recommandé)

```bash
./scripts/start-local-app.sh
```

Ce script :
1. Démarre Colima (`--memory 5`).
2. Lance l'infrastructure (`postgres`, `rabbitmq`, `keycloak`, `config-server`, `discovery-server`, `access-service`) et attend leurs healthchecks.
3. Démarre séquentiellement `crop-engine`, `parcel-service`, `sensor-service`, `irrigation-engine`, `irrigation-service`, `notification-service`, `history-service`, `dashboard-service` et `api-gateway`. Le diagnostic maladie nécessite encore le démarrage distinct de `disease-ai-service` et `disease-service`.
4. Lance le serveur Angular sur `http://localhost:4200`.

## 4. Démarrage manuel Docker Compose (Backend + IA)

```bash
cd "Ard Al Khair Backend"
docker compose -f compose.yml -f compose.local-memory.yml \
  --profile access --profile cloud --profile irrigation up -d
```

Et pour le frontend Angular :

```bash
cd "Ard Al Khair frontend"
npm install
npm start
```

## 5. Arrêt propre et vérification de persistance

```bash
cd "Ard Al Khair Backend"
docker compose -f compose.yml -f compose.local-memory.yml \
  --profile access --profile cloud --profile irrigation down
```

Les volumes nommés (`postgres-data`, `rabbitmq-data`, `irrigation-amqp-state`) conservent toutes les données entre les redémarrages. Ne pas utiliser `down -v` sauf pour réinitialiser complètement les bases.

## 6. URLs et ports exposés

| Composant | Port | URL |
|---|---|---|
| Frontend Angular | `4200` | http://localhost:4200 |
| API Gateway | `8080` | http://127.0.0.1:8080 |
| Access Service | `8081` | http://127.0.0.1:8081 |
| Parcel Service | `8082` | http://127.0.0.1:8082 |
| Sensor Service | `8083` | http://127.0.0.1:8083 |
| Irrigation Service | `8084` | http://127.0.0.1:8084 |
| Dashboard Service | `8085` | http://127.0.0.1:8085 |
| Notification Service | `8086` | http://127.0.0.1:8086 |
| Disease Service | `8087` | http://127.0.0.1:8087 |
| History Service | `8088` | http://127.0.0.1:8088 |
| Eureka Discovery | `8761` | http://127.0.0.1:8761 |
| Keycloak | `9090` | http://localhost:9090 |
| Disease AI Service | `18002` | http://127.0.0.1:18002 |
| PostgreSQL 17 | `5432` | `127.0.0.1:5432` |
