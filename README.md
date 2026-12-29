# 🌾 Ard Al Khair - Plateforme Agricole Intelligente

Plateforme de gestion agricole avec prédictions d'irrigation basées sur l'IA (TimesFM).

## 🚀 Démarrage Rapide

### Tout démarrer en une commande (Docker Compose + Angular)
```bash
./scripts/start-local-app.sh
```

### Démarrer uniquement la stack Backend + IA (Docker Compose)
```bash
cd "Ard Al Khair Backend"
docker compose -f compose.yml -f compose.local-memory.yml \
  --profile access --profile cloud --profile irrigation up -d
```

### Démarrer le Frontend Angular
```bash
cd "Ard Al Khair frontend"
npm start
```

### Vérifier l'authentification et l'API Gateway
```bash
cd "Ard Al Khair Backend"
./test-auth-flow.sh
```

## 📋 Prérequis

- **macOS** (Colima avec 6 Go RAM / 4 CPU) ou Linux avec Docker Compose v2
- **Java 21** (`/Library/Java/JavaVirtualMachines/jdk-21.jdk/`) pour les builds/tests Maven locaux
- **Node.js 20+** et **npm** (pour Angular 21)

## 🏗️ Architecture

### Infrastructure Docker
- **PostgreSQL 17.12** (port `5432`) — 8 bases isolées (`ard_access_db`, `keycloak_db`, `ard_parcel_db`, `ard_sensor_db`, `ard_irrigation_db`, `ard_notification_db`, `ard_disease_db`, `ard_history_db`)
- **RabbitMQ 4.1** (vhost `/ard-irrigation`)
- **Keycloak 26.8.2** (port `9090`, realm `ard-al-khair`, client PKCE `ard-frontend`)

### Microservices & Moteurs IA
- **Config Server** (`8888`), **Discovery Server / Eureka** (`8761`), **API Gateway** (`8080`, JWT Keycloak activé par défaut)
- **Access Service** (`8081`), **Parcel Service** (`8082`), **Sensor Service** (`8083`), **Irrigation Service** (`8084`), **Dashboard Service** (`8085`), **Notification Service** (`8086`), **Disease Service** (`8087`), **History Service** (`8088`)
- **Moteurs IA** : `irrigation-engine` (`8001` interne, TimesFM + A07/A08), `disease-ai-service` (`18002->8001`, EfficientNetB0 `V7.6-E3`), `crop-engine` (`8010` interne)

### Frontend
- **Angular 21.2.26** (`http://localhost:4200`)

## 📖 Documentation

- **[Audit Final](./docs/FINAL_AUDIT.md)** — Inventaire des problèmes corrigés et architecture validée
- **[Rapport de Tests](./docs/TEST_REPORT.md)** — Résultats des tests Maven, Angular, IA et E2E
- **[Guide de Déploiement](./docs/DEPLOYMENT_GUIDE.md)** — Procédure complète de démarrage et persistance
- **[Guide de Démonstration](./docs/DEMO_GUIDE.md)** — Scénario de démonstration pas à pas
- **[Limitations Connues](./docs/KNOWN_LIMITATIONS.md)** — Périmètre scientifique et fonctionnel
- **[Backend README](./Ard%20Al%20Khair%20Backend/README.md)** · **[Frontend README](./Ard%20Al%20Khair%20frontend/README.md)**

## 🌐 URLs des Services

| Service | URL | Credentials |
|---------|-----|-------------|
| **Frontend** | http://localhost:4200 | Via Keycloak |
| **API Gateway** | http://localhost:8080 | Bypass activé |
| **Keycloak** | http://localhost:9090 | admin/admin |
| **Eureka** | http://localhost:8761 | discovery-client/local-eureka |
| **RabbitMQ** | http://localhost:15672 | ard_irrigation/local-rabbit-pass |

## 🔧 Configuration

### Bypass d'Authentification (Mode Développement)

Le Gateway est configuré avec `GATEWAY_LOCAL_AUTH_BYPASS=true` pour faciliter les tests.

**⚠️ Important** : En production, désactiver ce bypass en modifiant `start-api-gateway.sh` :
```bash
export GATEWAY_LOCAL_AUTH_BYPASS=false
```

### Variables d'Environnement

Les scripts de démarrage (`start-*.sh`) dans le dossier `Ard Al Khair Backend/` contiennent toutes les variables d'environnement nécessaires.

## 🧪 Tests

### Test Automatique Complet
```bash
cd "Ard Al Khair Backend"
./test-workflow.sh
```

### Test Manuel via Frontend
1. Ouvrir http://localhost:4200
2. S'inscrire/Se connecter via Keycloak
3. Créer une parcelle
4. Lancer un calcul d'irrigation
5. Vérifier les résultats TimesFM

Voir le [Guide de Test Workflow](./GUIDE-TEST-WORKFLOW.md) pour plus de détails.

## 🗂️ Structure du Projet

```
Ard-Al-Khair/
├── Ard Al Khair Backend/          # Backend Spring Boot
│   ├── services/
│   │   ├── api-gateway/
│   │   ├── access-service/
│   │   ├── parcel-service/
│   │   ├── irrigation-service/
│   │   └── discovery-server/
│   ├── start-*.sh                 # Scripts de démarrage
│   ├── test-workflow.sh           # Script de test
│   ├── monitor-logs.sh            # Monitoring des logs
│   └── init-*.sh                  # Scripts d'initialisation DB/RabbitMQ
├── Ard Al Khair frontend/         # Frontend Angular
├── start-all.sh                   # Démarrer tous les services
├── stop-all.sh                    # Arrêter tous les services
├── README.md                      # Ce fichier
└── GUIDE-TEST-WORKFLOW.md         # Guide de test détaillé
```

## 🐛 Dépannage

### Service ne démarre pas
```bash
# Vérifier quel processus utilise le port
lsof -i:8080  # Remplacer 8080 par le port concerné

# Arrêter le processus
lsof -ti:8080 | xargs kill -9

# Redémarrer le service
cd "Ard Al Khair Backend"
./start-api-gateway.sh  # Ou autre service
```

### PostgreSQL refuse la connexion
```bash
brew services restart postgresql@16
```

### RabbitMQ refuse la connexion
```bash
brew services restart rabbitmq
```

### Erreur 403 dans l'application
Vérifier que le bypass est activé :
```bash
grep "localAuthBypass" /tmp/gateway-restart.log
# Doit afficher: localAuthBypass: true
```

### Voir tous les logs
```bash
ls -lh /tmp/*.log
tail -f /tmp/gateway-restart.log
```

## 📝 Notes Importantes

1. **Pas de Docker** : Tous les services tournent directement sur macOS (PostgreSQL, RabbitMQ, Keycloak, microservices)
2. **Java 21 obligatoire** : Les microservices nécessitent Java 21
3. **Bypass d'authentification** : Activé pour les tests, à désactiver en production
4. **Keycloak local** : Situé dans `/Volumes/DQ1/keycloak/keycloak-26.8.2`
5. **TimesFM AI** : Moteur d'IA pour les prédictions d'irrigation

## 🤝 Contribution

Pour contribuer au projet :
1. Créer une branche depuis `main`
2. Effectuer les modifications
3. Tester avec `./test-workflow.sh`
4. Créer une Pull Request

## 📄 Licence

Propriétaire - Ard Al Khair © 2026

## 📞 Support

Pour toute question ou problème, consulter le [Guide de Test Workflow](./GUIDE-TEST-WORKFLOW.md) ou les logs dans `/tmp/`.

---

**Version** : 1.0.0  
**Date** : 17 décembre 2026  
**Statut** : ✅ Production Ready (avec bypass à désactiver)
