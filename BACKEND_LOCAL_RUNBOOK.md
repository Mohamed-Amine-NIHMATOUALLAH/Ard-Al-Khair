# Backend local — Ard Al Khair

## Source d’identité

Le compte de démonstration existe dans le Keycloak natif de `/Volumes/DQ1/keycloak/keycloak-26.8.2`, exposé sur `127.0.0.1:9090`. Le conteneur `keycloak` de Compose est un **autre realm avec une autre clé de signature**. Le démarrer en parallèle provoque des `401 invalid_token` même lorsque la connexion dans le navigateur réussit. Le profil local ci-dessous garde la vérification JWT et fait lire à tous les services les clés du Keycloak natif. Ne démarrez pas le conteneur Keycloak pour cette démonstration.

## Démarrage

1. Démarrer le Keycloak natif depuis son installation existante :

   ```bash
   cd /Volumes/DQ1/keycloak/keycloak-26.8.2
   ./bin/kc.sh start-dev --http-port=9090 --http-host=127.0.0.1
   ```

2. Dans un autre terminal :

   ```bash
   cd /Volumes/DQ1/Ard-Al-Khair
   ./scripts/start-backend-native.sh
   ```

Le script utilise Colima, `compose.yml`, `compose.local-memory.yml` et `compose.native-keycloak.yml`. Il détermine l’adresse de l’hôte depuis la VM, démarre PostgreSQL et RabbitMQ avant les services Java, vérifie leurs états de santé et ne supprime aucun volume.

## Ports et vérification

| Service | Port hôte | Contrôle |
| --- | ---: | --- |
| Keycloak natif | 9090 | `/realms/ard-al-khair/.well-known/openid-configuration` |
| Eureka | 8761 | `/actuator/health/readiness` |
| Gateway | 8080 | `/actuator/health` |
| Access | 8081 | `/actuator/health` |
| Parcelles | 8082 | `/actuator/health` |
| Capteurs | 8083 | `/actuator/health` |
| Irrigation | 8084 | `/actuator/health` |
| Dashboard | 8085 | `/actuator/health` |
| Notifications | 8086 | `/actuator/health` |
| Maladies | 8087 | `/actuator/health` |
| Historique | 8088 | `/actuator/health` |

Le Config Server est accessible **dans le réseau Compose** sur `config-server:8888`. La Gateway utilise des adresses directes pour ses routes locales ; Eureka enregistre les services construits avec le profil Maven `spring-cloud`, mais n’est pas requis pour résoudre ces routes. Les réponses `401` sans jeton sur les API métier sont normales.

Le mapper `sensor-service-audience` du client `ard-frontend` doit définir `included.custom.audience=ard-sensor-service`. Un ancien `included.client.audience=ard-sensor-service` ne produit pas cette audience si le client référencé n’existe pas. Après sa correction dans le realm actif, se reconnecter pour obtenir un nouveau jeton ; un jeton émis avant la correction reste inchangé.

Si `colima list` indique `Broken` et que `colima start` signale un socket `ha.sock` refusé, vérifier le PID dans `/Volumes/DQ1/Colima-Data/_lima/colima/ha.pid`, arrêter uniquement ce processus Lima orphelin, puis relancer Colima. Ne supprimez pas le disque ni les volumes.

## Tests ciblés

```bash
cd '/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend'
JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home ./mvnw -B -ntp -pl services/api-gateway,services/config-server,services/discovery-server -am test
```

Le JDK 21 est obligatoire pour ces tests. Les codes `400` signalent des données refusées par une validation et les `500` doivent être analysés avec la route, l’horodatage et les journaux du service concerné : une santé HTTP 200 seule ne prouve pas tous les parcours métier.
