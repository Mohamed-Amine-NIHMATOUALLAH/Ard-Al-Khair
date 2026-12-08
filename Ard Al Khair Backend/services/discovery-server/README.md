# Discovery Server

Eureka tient le registre interne des instances. Les clients utilisent leur `spring.application.name` comme identifiant logique, renouvellent leur bail et se désenregistrent à l’arrêt. Access Service s’enregistre sous `access-service`. Gateway interroge le registre pour trouver une instance disponible.

## Lancement local

Depuis le répertoire backend avec Java 21 et PowerShell 5.1, renseigner `EUREKA_USERNAME` et `EUREKA_PASSWORD` dans l’environnement du processus, puis lancer le serveur.

```powershell
.\mvnw.cmd -B -ntp -pl services/discovery-server -am package
java -jar .\services\discovery-server\target\discovery-server-0.1.0.jar
```

Le serveur écoute sur `127.0.0.1:8761`. Le tableau de bord sur `/` et le registre sur `/eureka/` exigent l’authentification HTTP Basic. Les clients transmettent leurs identifiants via leur URL Eureka, avec encodage URI des caractères réservés. Employer des identifiants distincts des comptes Keycloak et un secret propre à chaque environnement. Réserver HTTP au poste local ou au réseau privé Compose et utiliser TLS si le trafic traverse un réseau non fiable.

L’import centralisé est désactivé en local par défaut. Pour l’activer, fournir `SPRING_CLOUD_CONFIG_ENABLED=true`, `SPRING_CONFIG_IMPORT=configserver:http://127.0.0.1:8888` et les variables `CONFIG_SERVER_USERNAME` et `CONFIG_SERVER_PASSWORD`. L’import obligatoire fait échouer le démarrage si Config Server est indisponible.

## Docker et disponibilité

Dans Compose, le profil cloud lance Discovery et ses dépendances avec `docker compose -f compose.yml -f compose.cloud.yml --profile cloud up -d --build discovery-server`. Utiliser des identifiants Eureka composés de caractères URI non réservés dans les variables Compose.

Depuis la racine du backend, construire l’image via `docker build -f services/discovery-server/Dockerfile -t ard-al-khair/discovery-server:0.1.0 .`. En conteneur, définir `SERVER_ADDRESS=0.0.0.0`, injecter les identifiants et conserver le port 8761 sur le réseau interne Compose. La sonde `GET /actuator/health/readiness` renvoie l’état du démarrage d’Eureka. Les sondes Actuator n’exposent que le statut global, sans détail de configuration.

Le serveur fonctionne en instance autonome, sans réplication entre pairs. Il conserve l’auto-préservation Eureka, qui peut maintenir temporairement au registre des instances dont les renouvellements ont cessé pendant un incident réseau. Un arrêt normal provoque un désenregistrement explicite et un client peut publier l’état `OUT_OF_SERVICE` avant une maintenance. En cas de disparition soudaine, les délais côté Gateway protègent les appels pendant la convergence du registre. Un redémarrage du serveur vide le registre en mémoire, puis les clients le reconstruisent automatiquement.

## Validation

```powershell
.\mvnw.cmd -B -ntp -pl services/discovery-server -am verify
```

Les tests HTTP vérifient le tableau de bord, le registre, les endpoints techniques ainsi que l’inscription, la découverte, le renouvellement, la mise hors service et le désenregistrement. Le rapport JaCoCo est généré dans `target/site/jacoco/`.
