# ARD AL KHAIR — Guide de reprise

**Projet en cours de développement.** Angular affiche les écrans agricoles avec des données simulées. Spring Boot fournit l’identité et les accès. PostgreSQL persiste les données et Keycloak fournit l’identité. Le branchement de l’interface à l’API reste à développer. Les modèles IA restent des projets indépendants.

## Prérequis et clonage

Installer Git, Node 20.19.5, npm 11.2.0, JDK 21 et Docker Desktop en mode conteneurs Linux avec Compose v2. Angular et Angular CLI sont en 21.2.26. Le lockfile accepte Node ^20.19.0, ^22.12.0 ou >=24.0.0. Maven Wrapper fixe Maven 3.10.2. Les commandes Windows utilisent PowerShell 5.1. Sous Linux et macOS, utiliser `./mvnw` et le shell local.

Après publication de la correction et attribution de l’accès au dépôt privé :

```powershell
$depot = 'URL_DU_DEPOT_COLLABORATIF'
git clone --branch main $depot Ard-Al-Khair
Set-Location Ard-Al-Khair
git switch -c feature/ma-tache
```

## Angular

Depuis la racine, dans un terminal dédié :

```powershell
Set-Location -LiteralPath 'Ard Al Khair frontend'
npm.cmd ci
npm.cmd run build
npm.cmd start
```

Ouvrir http://localhost:4200. Le manifeste et son lockfile déterminent les dépendances. `src/` contient le code et les assets. L’interface actuelle fonctionne sur données simulées sans fichier d’environnement.

## Backend

Depuis la racine, dans un second terminal :

```powershell
Set-Location -LiteralPath 'Ard Al Khair Backend'
java -version
.\mvnw.cmd package
if (!(Test-Path -LiteralPath .env)) { Copy-Item -LiteralPath .env.example -Destination .env }
```

Renseigner quatre mots de passe distincts dans le fichier local. `POSTGRES_ADMIN_PASSWORD` sert à PostgreSQL, `ACCESS_DB_PASSWORD` au rôle applicatif, `KEYCLOAK_DB_PASSWORD` au rôle Keycloak et `KEYCLOAK_ADMIN_PASSWORD` au compte d’amorçage `KEYCLOAK_ADMIN_USER`. `ACCESS_ADMIN_MFA_ACR` est facultatif et vaut `ard-admin-mfa` par défaut. Le profil `local` fournit des valeurs locales par défaut à `ACCESS_DB_URL`, `ACCESS_DB_USER`, `ACCESS_OIDC_ISSUER` et `ACCESS_OIDC_JWKS`. Le profil de base attend une configuration explicite de ces variables.

```powershell
docker compose --profile access --profile mail-test config --quiet
docker compose --profile access --profile mail-test up -d --build --wait
docker compose --profile access --profile mail-test ps
Invoke-RestMethod http://127.0.0.1:8081/actuator/health
Invoke-RestMethod http://localhost:9090/realms/ard-al-khair/.well-known/openid-configuration
Invoke-WebRequest -UseBasicParsing http://127.0.0.1:8025/
```

| Service | Adresse ou port |
| --- | --- |
| Angular | http://localhost:4200 |
| PostgreSQL | 127.0.0.1:5432 |
| Keycloak | http://localhost:9090 |
| Mailpit | http://127.0.0.1:8025 |
| Access Service | http://127.0.0.1:8081 |

Depuis PowerShell 5.1, cette commande vérifie le statut attendu de l’API sans jeton :

```powershell
try {
    (Invoke-WebRequest -UseBasicParsing http://127.0.0.1:8081/api/v1/accounts).StatusCode
} catch {
    if ($null -eq $_.Exception.Response) { throw }
    [int]$_.Exception.Response.StatusCode
}
```

Attendre 401. Pour les parcours authentifiés, créer des comptes de développement dans le nouveau realm et suivre les guides métier et contrats du backend. Pour lancer la JVM sur l’hôte, démarrer uniquement les dépendances avec `docker compose up -d --wait postgres keycloak`, définir `ACCESS_DB_PASSWORD` dans l’environnement du terminal, puis exécuter `.\mvnw.cmd -pl services/access-service spring-boot:run '-Dspring-boot.run.profiles=local'`. Lancer `.\mvnw.cmd verify` avec Docker accessible pour les tests Testcontainers.

## Arrêt et problèmes courants

```powershell
docker compose --profile access --profile mail-test stop
```

Cette commande conserve le volume. Si un port est occupé, identifier le processus avec `Get-NetTCPConnection -State Listen` ou utiliser le script de validation isolée. L’initialisation PostgreSQL et l’import du realm s’effectuent sur une nouvelle instance. Modifier `.env` ne change pas les comptes déjà initialisés. En cas d’échec, vérifier `docker compose ps` puis `docker compose logs --tail 100 postgres keycloak access-service`. Pour une installation qui échoue au téléchargement, vérifier l’accès aux registres npm, Maven et Docker ainsi que les versions locales.

## Travail en équipe

Créer une branche par tâche, vérifier `git status` et `git diff --cached`, pousser la branche avec `git push -u origin feature/ma-tache` puis ouvrir une pull request. Pour repartir d’un `main` propre, exécuter `git switch main` puis `git pull --ff-only`. Pour le prochain parcours d’intégration, convenir du contrat avec le binôme avant de relier l’interface à l’API.

## Choisir le mode de développement

En mode **Angular local**, conserver le démarrage du backend depuis son dossier et lancer `npm.cmd start` depuis le frontend. Le navigateur bénéficie du rechargement automatique.

En mode **Docker complet**, préparer le même fichier d’environnement backend puis, depuis la racine du clone, démarrer les cinq services :

```powershell
docker compose --profile access --profile mail-test config --quiet
docker compose --profile access --profile mail-test up -d --build --wait
docker compose --profile access --profile mail-test ps
Invoke-WebRequest -UseBasicParsing http://127.0.0.1:4200/healthz
Invoke-WebRequest -UseBasicParsing http://127.0.0.1:4200/tableau-de-bord
```

Ouvrir ensuite `http://127.0.0.1:4200/tableau-de-bord` dans le navigateur puis actualiser. Le mode complet a son propre volume PostgreSQL. Les deux modes partagent les mêmes ports hôte et s’utilisent à tour de rôle. Le dépôt utilisé pour le clonage sera l’URL collaborative communiquée après validation de la stratégie Git. Voir le [guide Docker](DOCKER.md) pour les ports et l’arrêt.
