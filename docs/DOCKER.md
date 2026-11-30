# Docker local

Le fichier Compose de la racine inclut celui du backend. Les contextes de build et les chemins des montages PostgreSQL et Keycloak sont résolus depuis le dossier backend. Son fichier .env reste local et sert aux deux modes.

| Service | Image ou construction | Port hôte | Contrôle de santé |
| --- | --- | --- | --- |
| Angular | Node 22.23.5, puis Nginx non privilégié 1.30.8 | 4200 | /healthz |
| Access Service | Dockerfile du module Maven | 8081 | /actuator/health |
| PostgreSQL | postgres:17.12 | 5432 | Présence des deux bases |
| Keycloak | quay.io/keycloak/keycloak:26.8.2 | 9090 | /health/ready interne |
| Mailpit | axllent/mailpit:v1.34.0 | 8025 | mailpit readyz |

Les ports sont liés à la boucle locale. Le frontend dispose de son propre réseau. Access Service attend PostgreSQL et Keycloak sains sur le réseau backend. Le frontend sert ses données de démonstration sans connexion à l’API.

Le mode complet utilise le projet ard-al-khair-full et son volume postgres-data. Le mode autonome utilise ard-al-khair-local et un autre volume postgres-data. Les deux modes publient les mêmes ports backend. Angular local et Nginx utilisent également le même port 4200. Choisir un mode à la fois. Les volumes sont propres à chaque projet et stop conserve leurs données.

Depuis la racine du clone, lancer la pile complète avec :
```powershell
docker compose --profile access --profile mail-test up -d --build --wait
docker compose --profile access --profile mail-test ps
```

Lancer la même commande depuis le dossier backend pour le mode autonome. Pour arrêter un mode, exécuter depuis son dossier de lancement :
```powershell
docker compose --profile access --profile mail-test stop
```
