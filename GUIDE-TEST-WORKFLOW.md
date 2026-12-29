# 🧪 Guide de Test du Workflow Complet - Ard Al Khair

## ✅ Configuration Actuelle

### Services Locaux (tous sur /Volumes/DQ1)
- ✅ **PostgreSQL 16.16** (port 5432) - 3 bases de données
- ✅ **RabbitMQ 4.4.2** (port 5672, management 15672)
- ✅ **Keycloak 26.8.2** (port 9090)
- ✅ **Discovery Server** (Eureka, port 8761)

### Microservices Spring Boot (Java 21)
- ✅ **API Gateway** (port 8080) - 🔓 **Bypass d'authentification activé**
- ✅ **Access Service** (port 8081)
- ✅ **Parcel Service** (port 8082)
- ✅ **Irrigation Service** (port 8084)

### Frontend
- ✅ **Angular** (port 4200)

---

## 🔓 Bypass d'Authentification

Le Gateway est configuré avec `GATEWAY_LOCAL_AUTH_BYPASS=true`, ce qui signifie :
- ✅ Toutes les routes API sont accessibles sans vérification JWT au niveau Gateway
- ✅ Plus d'erreur 403 après inscription/connexion
- ⚠️  Les backends utilisent toujours le JWT pour extraire l'identité utilisateur (sub, email, roles)
- ⚠️  Il faut quand même s'authentifier via Keycloak pour obtenir un token

**En production : Désactiver ce bypass en mettant `GATEWAY_LOCAL_AUTH_BYPASS=false`**

---

## 🚀 Démarrage Rapide

### 1. Vérifier tous les services
```bash
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
./test-workflow.sh
```

### 2. Démarrer les services si besoin
```bash
# Frontend
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair frontend"
npm start

# Keycloak
/Volumes/DQ1/keycloak/keycloak-26.8.2/bin/kc.sh start-dev --http-port=9090

# Backend services
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
./start-discovery-server.sh
./start-api-gateway.sh
./start-access-service.sh
./start-parcel-service.sh
./start-irrigation-service.sh
```

### 3. Surveiller les logs en temps réel
```bash
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
./monitor-logs.sh
```

---

## 🧪 Tests à Effectuer

### Test 1 : Inscription/Connexion Utilisateur

1. **Ouvrir le frontend** : http://localhost:4200

2. **Créer un compte utilisateur** :
   - Cliquer sur "S'inscrire" ou "Créer un compte"
   - Remplir le formulaire d'inscription
   - Valider

3. **Vérification attendue** :
   - ✅ Pas d'erreur 403 après l'inscription
   - ✅ Redirection vers Keycloak pour l'authentification
   - ✅ Redirection vers l'application après connexion
   - ✅ Accès aux pages internes de l'application

### Test 2 : Création de Parcelle

1. **Naviguer vers la page de gestion des parcelles**

2. **Créer une nouvelle parcelle** :
   - Nom : "Parcelle Test 1"
   - Surface : 10 hectares
   - Type de culture : Tomate
   - Coordonnées GPS (exemple) : 
     - Latitude : 33.5731
     - Longitude : -7.5898

3. **Vérification attendue** :
   - ✅ La parcelle est créée sans erreur
   - ✅ La parcelle apparaît dans la liste
   - ✅ Les données sont sauvegardées dans PostgreSQL

4. **Vérifier en base de données** :
```bash
psql -h localhost -U ard_parcel_user -d ard_parcel_db -c "SELECT * FROM parcels;"
```

### Test 3 : Workflow d'Irrigation Complet

1. **Sélectionner la parcelle créée**

2. **Ajouter des capteurs** (si l'interface le permet) :
   - Température
   - Humidité du sol
   - Pluviométrie

3. **Lancer un calcul d'irrigation** :
   - Cliquer sur "Calculer irrigation" ou équivalent
   - Sélectionner la période (ex: 7 jours)

4. **Vérification attendue** :
   - ✅ Le calcul démarre sans erreur
   - ✅ Le service d'irrigation reçoit la demande
   - ✅ TimesFM AI génère les prédictions
   - ✅ Les résultats s'affichent dans l'interface
   - ✅ Les données sont persistées

5. **Rafraîchir la page** :
   - ✅ Les résultats sont toujours là (vérification de la persistance)

6. **Vérifier dans RabbitMQ** :
   - Ouvrir http://localhost:15672
   - Login : `ard_irrigation` / `local-rabbit-pass`
   - Vérifier la queue `/ard-irrigation`
   - ✅ Les messages sont bien échangés

7. **Vérifier en base de données** :
```bash
psql -h localhost -U ard_irrigation_user -d ard_irrigation_db -c "SELECT * FROM irrigation_calculations ORDER BY created_at DESC LIMIT 5;"
```

### Test 4 : Persistance et Rafraîchissement

1. **Noter l'état actuel** :
   - Nombre de parcelles
   - Résultats d'irrigation affichés

2. **Fermer complètement le navigateur**

3. **Rouvrir et se reconnecter** :
   - Ouvrir http://localhost:4200
   - Se connecter avec le même compte

4. **Vérification attendue** :
   - ✅ Toutes les parcelles sont toujours là
   - ✅ Les résultats d'irrigation sont conservés
   - ✅ L'historique est complet

---

## 🔍 Monitoring et Débogage

### Logs des Services

#### Gateway
```bash
tail -f /tmp/gateway-restart.log
```

#### Access Service
```bash
# Chercher le PID du service
lsof -ti:8081
# Voir les logs (si lancé avec mvn)
tail -f services/access-service/target/*.log
```

#### Vérifier les requêtes dans les logs Gateway
```bash
grep "correlationId" /tmp/gateway-restart.log | tail -20
```

### Vérifier l'état des bases de données

```bash
# Access DB
psql -h localhost -U ard_access_user -d ard_access_db -c "\dt"

# Parcel DB
psql -h localhost -U ard_parcel_user -d ard_parcel_db -c "\dt"

# Irrigation DB
psql -h localhost -U ard_irrigation_user -d ard_irrigation_db -c "\dt"
```

### Vérifier RabbitMQ

**Interface Web** : http://localhost:15672
- Login : `ard_irrigation` / `local-rabbit-pass`
- Vérifier vhost : `/ard-irrigation`
- Vérifier les queues et les messages

**CLI** :
```bash
rabbitmqctl list_queues -p /ard-irrigation
rabbitmqctl list_exchanges -p /ard-irrigation
```

### Vérifier Eureka (Discovery Server)

**Interface Web** : http://localhost:8761
- Login : `discovery-client` / `local-eureka`
- Vérifier que les services sont enregistrés (Note: en mode local, ils ne s'auto-enregistrent pas toujours)

---

## 🐛 Problèmes Courants

### Erreur 403 après connexion

**Cause** : Le bypass n'est pas activé ou le Gateway n'a pas redémarré

**Solution** :
```bash
# Vérifier le bypass dans les logs
grep "localAuthBypass" /tmp/gateway-restart.log

# Si false, redémarrer le Gateway
lsof -ti:8080 | xargs kill -9
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
./start-api-gateway.sh
```

### Service ne répond pas

**Vérifier si le service tourne** :
```bash
lsof -i:8080  # Gateway
lsof -i:8081  # Access
lsof -i:8082  # Parcel
lsof -i:8084  # Irrigation
```

**Redémarrer le service** :
```bash
# Exemple pour le Gateway
lsof -ti:8080 | xargs kill -9
./start-api-gateway.sh
```

### Keycloak ne démarre pas

**Vérifier les processus** :
```bash
ps aux | grep keycloak
```

**Redémarrer Keycloak** :
```bash
pkill -f keycloak
/Volumes/DQ1/keycloak/keycloak-26.8.2/bin/kc.sh start-dev --http-port=9090 &
```

### PostgreSQL refuse la connexion

**Vérifier le service** :
```bash
brew services list | grep postgresql
```

**Redémarrer PostgreSQL** :
```bash
brew services restart postgresql@16
```

### RabbitMQ refuse la connexion

**Vérifier le service** :
```bash
brew services list | grep rabbitmq
```

**Redémarrer RabbitMQ** :
```bash
brew services restart rabbitmq
```

---

## 📊 URLs Utiles

| Service | URL | Credentials |
|---------|-----|-------------|
| **Frontend** | http://localhost:4200 | Via Keycloak |
| **API Gateway** | http://localhost:8080 | Bypass activé |
| **Keycloak Admin** | http://localhost:9090 | admin/admin |
| **Eureka Dashboard** | http://localhost:8761 | discovery-client/local-eureka |
| **RabbitMQ Management** | http://localhost:15672 | ard_irrigation/local-rabbit-pass |
| **Access Service Health** | http://localhost:8081/actuator/health | Public |
| **Parcel Service Health** | http://localhost:8082/actuator/health | Public |
| **Irrigation Service Health** | http://localhost:8084/actuator/health | Public |

---

## 🎯 Checklist de Test Complet

- [ ] Tous les services sont démarrés (`./test-workflow.sh` passe)
- [ ] Frontend accessible sur http://localhost:4200
- [ ] Inscription utilisateur fonctionne (pas d'erreur 403)
- [ ] Connexion utilisateur fonctionne
- [ ] Création de parcelle fonctionne
- [ ] Les parcelles sont sauvegardées en base
- [ ] Calcul d'irrigation démarre sans erreur
- [ ] TimesFM retourne des résultats
- [ ] Les résultats s'affichent dans le frontend
- [ ] Rafraîchissement de page conserve les données
- [ ] Reconnexion après fermeture du navigateur conserve les données
- [ ] RabbitMQ échange les messages correctement
- [ ] Les logs ne montrent pas d'erreurs critiques

---

## 📝 Notes Importantes

1. **Bypass d'authentification** : Activé uniquement pour les tests. À désactiver en production.

2. **Services locaux** : Tous les services (PostgreSQL, RabbitMQ, Keycloak) tournent directement sur macOS via Homebrew, pas de Docker.

3. **Java 21** : Tous les microservices Spring Boot utilisent Java 21.

4. **Keycloak** : Fournit l'authentification OAuth2/OIDC. Le token JWT est toujours nécessaire pour l'identité utilisateur.

5. **TimesFM AI** : Moteur d'IA pour les prédictions d'irrigation (si intégré).

---

## 🔄 Redémarrage Complet

Si vous avez besoin de tout redémarrer :

```bash
# 1. Arrêter tous les services
lsof -ti:4200,8080,8081,8082,8084,8761,9090 | xargs kill -9 2>/dev/null
pkill -f keycloak

# 2. Redémarrer l'infrastructure
brew services restart postgresql@16
brew services restart rabbitmq

# 3. Démarrer Keycloak
/Volumes/DQ1/keycloak/keycloak-26.8.2/bin/kc.sh start-dev --http-port=9090 &
sleep 10

# 4. Démarrer les services backend
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
./start-discovery-server.sh &
sleep 15
./start-api-gateway.sh &
./start-access-service.sh &
./start-parcel-service.sh &
./start-irrigation-service.sh &
sleep 20

# 5. Démarrer le frontend
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair frontend"
npm start &

# 6. Vérifier
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
./test-workflow.sh
```

---

**Date de création** : 17 décembre 2026
**Auteur** : Configuration automatisée par Kiro AI
**Version** : 1.0
