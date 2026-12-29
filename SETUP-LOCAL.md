# Configuration Locale Ard Al Khair (Sans Docker)

## ✅ Infrastructure Installée

Toute l'infrastructure est installée localement sur DQ1 avec Homebrew :

- **PostgreSQL 16.16** → `localhost:5432`
- **RabbitMQ 4.4.2** → `localhost:5672` (Management UI: `localhost:15672`)
- **Keycloak 26.8.2** → `localhost:9090`

## 📊 Bases de Données PostgreSQL

Trois bases de données créées avec leurs utilisateurs dédiés :

```bash
ard_access_db       → ard_access_user
ard_parcel_db       → ard_parcel_user
ard_irrigation_db   → ard_irrigation_user
```

Mots de passe définis dans `.env.local`

## 🐰 Configuration RabbitMQ

- **Virtual Host** : `/ard-irrigation`
- **Utilisateur** : `ard_irrigation` (administrator)
- **Mot de passe** : `local-rabbit-pass`
- **Management UI** : http://localhost:15672

## 🔐 Keycloak

- **Emplacement** : `/Volumes/DQ1/keycloak/keycloak-26.8.2`
- **Port** : `9090`
- **Realm** : `ard-al-khair`
- **Theme custom** : Installé (login, inscription, mot de passe oublié)

### Démarrer Keycloak

```bash
cd /Volumes/DQ1/keycloak/keycloak-26.8.2
./bin/kc.sh start-dev --http-port=9090 --import-realm
```

## 🚀 Démarrage Rapide

### 1. Démarrer l'infrastructure

```bash
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
./start-all-local.sh
```

### 2. Démarrer Keycloak (si pas déjà fait)

```bash
cd /Volumes/DQ1/keycloak/keycloak-26.8.2
./bin/kc.sh start-dev --http-port=9090 --import-realm &
```

### 3. Démarrer les services backend (dans des terminaux séparés)

```bash
# Terminal 1
./start-access-service.sh

# Terminal 2
./start-parcel-service.sh

# Terminal 3
./start-irrigation-service.sh

# Terminal 4
./start-api-gateway.sh
```

### 4. Démarrer le frontend Angular

```bash
cd "../Ard Al Khair frontend"
npm start
```

## 🌐 URLs des Services

| Service | URL | Status |
|---------|-----|--------|
| **Frontend Angular** | http://localhost:4200 | ✅ |
| **API Gateway** | http://localhost:8080 | ✅ |
| **Access Service** | http://localhost:8081 | ✅ |
| **Parcel Service** | http://localhost:8082 | ✅ |
| **Irrigation Service** | http://localhost:8084 | ✅ |
| **Keycloak** | http://localhost:9090 | ✅ |
| **RabbitMQ Management** | http://localhost:15672 | ✅ |

## 🔧 Scripts Utilitaires

| Script | Description |
|--------|-------------|
| `init-databases.sh` | Initialiser les bases PostgreSQL |
| `init-rabbitmq.sh` | Configurer RabbitMQ (vhosts, users) |
| `start-access-service.sh` | Démarrer Access Service |
| `start-parcel-service.sh` | Démarrer Parcel Service |
| `start-irrigation-service.sh` | Démarrer Irrigation Service |
| `start-api-gateway.sh` | Démarrer API Gateway |
| `start-all-local.sh` | Vérifier et démarrer l'infrastructure |

## 🧪 Test du Workflow Complet

1. Ouvrir http://localhost:4200
2. S'inscrire / Se connecter via Keycloak
3. Créer ou ouvrir une parcelle
4. Lancer le calcul d'irrigation (TimesFM AI)
5. Vérifier les résultats
6. Rafraîchir la page → vérifier la persistance des données

## 🛠️ Commandes Utiles

### PostgreSQL

```bash
# Se connecter à une base
export PATH="/opt/homebrew/opt/postgresql@16/bin:$PATH"
psql -U ard_access_user -d ard_access_db

# Lister les bases
psql postgres -c "\l"

# Redémarrer PostgreSQL
brew services restart postgresql@16
```

### RabbitMQ

```bash
# Lister les vhosts
export PATH="/opt/homebrew/opt/rabbitmq/sbin:$PATH"
rabbitmqctl list_vhosts

# Lister les connexions actives
rabbitmqctl list_connections

# Redémarrer RabbitMQ
brew services restart rabbitmq
```

### Vérifier la santé des services

```bash
curl http://localhost:8081/actuator/health  # Access
curl http://localhost:8082/actuator/health  # Parcel
curl http://localhost:8084/actuator/health  # Irrigation
curl http://localhost:8080/actuator/health  # Gateway
```

## 📝 Notes Importantes

- **Java 21** est requis pour les services Spring Boot
- Les services utilisent le **profil `local`** par défaut
- Tous les services se connectent à **Keycloak sur localhost:9090**
- **Docker n'est plus nécessaire** pour le développement
- Les données sont persistées localement dans PostgreSQL

## 🐛 Dépannage

### Service ne démarre pas

Vérifier les logs dans le terminal où le service a été lancé.

### Problème de connexion PostgreSQL

```bash
# Vérifier que PostgreSQL écoute
lsof -i :5432

# Vérifier les logs
tail -f /opt/homebrew/var/log/postgresql@16.log
```

### Problème de connexion RabbitMQ

```bash
# Vérifier que RabbitMQ écoute
lsof -i :5672

# Vérifier les logs
tail -f /opt/homebrew/var/log/rabbitmq/rabbit@localhost.log
```

### Keycloak ne démarre pas

```bash
# Vérifier le port
lsof -i :9090

# Lancer en mode debug
cd /Volumes/DQ1/keycloak/keycloak-26.8.2
./bin/kc.sh start-dev --http-port=9090 --import-realm --log-level=DEBUG
```

## 🎯 Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                     Frontend Angular                         │
│                   http://localhost:4200                      │
└──────────────────────┬──────────────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────────────┐
│                     API Gateway (8080)                       │
└───────┬────────────┬────────────┬────────────────────────────┘
        │            │            │
        ▼            ▼            ▼
┌──────────┐  ┌──────────┐  ┌────────────┐
│ Access   │  │ Parcel   │  │ Irrigation │
│ (8081)   │  │ (8082)   │  │ (8084)     │
└────┬─────┘  └────┬─────┘  └─────┬──────┘
     │             │               │
     ▼             ▼               ▼
┌─────────────────────────────────────────┐
│          PostgreSQL (5432)              │
│  ard_access_db | ard_parcel_db |        │
│                  ard_irrigation_db      │
└─────────────────────────────────────────┘

                                  ┌──────────────┐
                                  │   RabbitMQ   │
                                  │    (5672)    │
                                  └──────┬───────┘
                                         │
                                         ▼
                                  ┌──────────────┐
                                  │  TimesFM AI  │
                                  │   Engine     │
                                  └──────────────┘

┌─────────────────────────────────────────────────────────────┐
│                   Keycloak (9090)                            │
│              Realm: ard-al-khair                             │
└─────────────────────────────────────────────────────────────┘
```

---

**Auteur** : Configuration automatisée par Kiro AI  
**Date** : 17 décembre 2026  
**Version** : 1.0 - Infrastructure locale sans Docker
