# ARD AL KHAIR — Guide de reprise

## Vérification de finalisation — 19 décembre 2026

- Le lancement local utilise désormais `Ard Al Khair Backend/compose.local-memory.yml` via `scripts/start-local-app.sh` : Colima a été porté à 6 Gio et le lanceur démarre les services par étapes. Les JVM applicatives ont un tas limité à 256 Mio et un seul processeur logique; leurs contrôles de santé laissent davantage de temps au démarrage. Ces réglages évitent la saturation constatée lors du démarrage simultané. Un ancien `ParcelApplication` Java lancé en profil `local` occupait le port 8082 sur macOS et renvoyait un faux `503` à la place du conteneur Compose; les deux anciens processus ont été arrêtés. Le port 8082 a ensuite répondu HTTP 200 depuis macOS. La santé d'un conteneur ne prouve pas à elle seule l'accessibilité du port macOS.
- La chaîne Angular → Gateway (authentification Keycloak active) → Parcel/Irrigation → RabbitMQ → moteur Python a été exécutée. Deux parcelles **techniques de test**, clairement nommées Meknès et Berkane, ont été créées depuis l’interface et enregistrées dans PostgreSQL. Elles ne représentent pas des exploitations réelles et ne portent aucune mesure SMAP ou IoT inventée.
- Le premier essai a exposé deux défauts d’exploitation : le conteneur moteur ciblait `host.lima.internal` au lieu du service Compose `rabbitmq`, et son image ancienne ne reconnaissait pas le schéma de réponse d’abstention. Le routage Compose a été corrigé et l’image moteur reconstruite depuis le code présent. Le nouvel essai de Berkane a rendu `ABSTAINED` dans Angular avec les raisons scientifiques affichées. La réponse et l’historique ont persisté après actualisation. La demande distincte de Meknès est aussi `COMPLETED` avec résultat `ABSTAINED` dans PostgreSQL et s’affiche dans Angular. Un nouveau calcul de Berkane, effectué le 19 décembre, montre uniquement les raisons pertinentes pour une prévision et reste visible après actualisation.
- L’assembleur transmet séparément la série régionale, la mesure locale qualifiée éventuelle et le contrat régional éventuel. Une mesure de parcelle ne peut plus être mélangée aux 512 observations régionales. Les irrigations effectivement enregistrées sont mappées au contrat A08. L’API de calcul automatique répond `202 Accepted` avec l’URL de suivi; le Gateway démarre avec `localAuthBypass=false`.
- L’interface utilise uniquement les coordonnées et la superficie pour soumettre une **prévision**; les caractéristiques agronomiques, météo et mesure locale sont requises pour les opérations qui en ont besoin. Le texte d’abstention de prévision a été recentré sur l’historique régional. Le menu Profil n’affiche plus en double les pages Profil, Paramètres et Sécurité. Les écrans Irrigation et Parcelles ont reçu une présentation en relief 3D décoratif, sans prétendre représenter une mesure réelle.
- Build Angular de production réussi le 19 décembre. Les 10 tests ciblés Irrigation Java et les 14 tests API Python ont réussi après correction de l’assemblage et reconstruction du moteur; les 29 tests Parcel avaient réussi avant cette correction.
- Le contrôle visuel à 1280 px a confirmé les pages Irrigation et Parcelles après correction des colonnes trop étroites. Le menu Profil comporte une seule entrée par destination. Le service Notifications a été démarré et son panneau affiche « Aucune notification » sans erreur de passerelle. Le service Historique a été démarré : le bouton PDF d’Irrigation a téléchargé `irrigation-report.pdf`, un PDF valide de 2 pages (2 709 octets), également enregistré en base.
- Les poids TimesFM locaux et le protocole A06 sont présents, mais **aucune inférence opérationnelle n’est attestée** : il manque la série SMAP de 512 jours qualifiée et le contrat approuvé de passage du produit 3-horaire à la série quotidienne. `operational_inputs_ready=false`. L’accès Earthdata et les collecteurs V3 référencés restent absents. Le `farm_id` du payload est encore `unassigned` car l’entité Parcel n’est pas reliée aux exploitations affichées. Ces dernières comportent des données de démonstration; elles ne sont pas une preuve de remontée de parcelles réelles.
- Colima utilise les disques situés dans `/Volumes/DQ1/Colima-Data/_lima`. L’ancienne sauvegarde du Mac n’est plus présente. Une nouvelle sauvegarde de la VM arrêtée a été créée sur DQ1 dans `/Volumes/DQ1/Colima-Data/_lima.backup-20261219` avec `cp -cRp` (clone APFS) : 19 fichiers de chaque côté et aucune différence lors d’un contrôle `rsync -aSni`. Le contrôle automatique d’autorisation a temporairement rejeté `colima start` pour limite d’usage jusqu’à 13 h 23; le redémarrage a ensuite réussi. Les ports frontend, Gateway et Keycloak ont tous répondu en HTTP 200 après relance.
- Après levée du blocage d’autorisation, Colima et la pile ont été relancés. Le Tableau de bord, initialement arrêté par l’absence de `WebClient.Builder`, a été corrigé, reconstruit et testé dans Angular : il affiche les 2 parcelles techniques, 3 ha, 0 capteur et l’activité des rapports. Keycloak a subi un arrêt mémoire pendant la construction Maven concurrente; après la fin de cette construction, il a été relancé et est resté sain avec Dashboard actif. Diagnostic demeure indisponible : l’image Java `disease-service` a été construite, mais le moteur IA Compose n’a pas fini sa construction TensorFlow. Les données Exploitations et plusieurs vues associées restent des démonstrations distinctes des parcelles enregistrées.
- Le cycle météo ECMWF IFS de 12 h du 19 décembre a été rejeté par Open-Meteo (HTTP 400, `run not available`); le cycle de 6 h répond (HTTP 200), mais dépasse la limite de fraîcheur A08 de 6 heures. La page Météo affiche donc une indisponibilité honnête à cet instant; ne pas compter ce parcours comme opérationnel en continu.
- `scripts/start-local-app.sh` regroupe le redémarrage de Colima, des services déjà construits dont Dashboard, du frontend et l’ouverture de la page Irrigation. Le frontend reste attaché au Terminal qui exécute ce lanceur. Sa syntaxe a été vérifiée avec `bash -n`; un démarrage de la pile via ce lanceur a réussi avant l’ajout de Dashboard à sa liste. Il ne démarre pas Diagnostic tant que son moteur Compose n’est pas prêt.

Les paragraphes datés du 18 décembre ci-dessous décrivent l’état **avant** ces corrections et sont conservés comme historique de diagnostic.

## Reprise opérationnelle — 18 décembre 2026

### Changements de cette reprise

- `ParcelInsightsService.weather()` utilise désormais Open-Meteo Single Runs avec le modèle `ecmwf_ifs`, le cycle UTC `run` explicite, `timezone=UTC`, `timeformat=iso8601` et le vent en m/s. La réponse conserve `issueAt` séparément de `retrievedAt`; les prévisions sont horaires et gardent leurs heures de validité.
- `retrievedAt` est désormais capturé après la réponse HTTP, et `calculation_at` après l’assemblage des sources, afin d’éviter qu’une météo valide paraisse reçue après son propre calcul. `IrrigationDataAssemblyService` transforme les valeurs horaires (rayonnement W/m² vers MJ/m² par heure, facteur 0,0036) sans fabriquer d’horodatage d’émission. L’opération `FORECAST` n’appelle pas météo/capteur, car le protocole TimesFM consomme uniquement l’historique régional; les opérations de recommandation continuent d’exiger ces entrées.
- Le repository SMAP sélectionne les 512 observations les plus récentes puis les renvoie en ordre chronologique croissant, requis par A08 et l’adaptateur.
- L’API moteur ne lance TimesFM en mode opérationnel qu’après qualification A08 de l’historique régional. Une série non qualifiée reste une abstention; le statut global `/irrigation/data-status` est maintenant décrit comme un instantané de cache, pas comme l’état d’une parcelle.
- Angular signale également stade de croissance, superficie, débit, contraintes JSON et coordonnées hors limites; le calcul reste désactivé tant que ces champs opérationnels manquent.
- Le contrôleur SMAP a été réaligné sur la règle d’architecture existante: l’accès à l’entité de parcelle reste dans le service.

### Sources et protocole vérifiés

- TimesFM ne requiert pas universellement 512 points pour chaque modèle. **Le protocole A06 gelé de ce projet** fixe `context_days=512` et l’adaptateur impose 512 observations quotidiennes UTC consécutives, en m³/m³. Les horizons sont 24, 48 et 72 heures. L’algorithme prédit l’humidité volumétrique régionale; ce n’est ni une mesure de la parcelle ni une recommandation/commande d’irrigation.
- Source SMAP référencée: NASA/NSIDC DAAC `SPL4SMGP`, version 008, DOI `10.5067/T5RUATAQREF8`, résolution EASE-Grid d’environ 9 km. Les granules sources sont en moyenne temporelle **3-horaire**; aucune méthode approuvée de conversion vers la série journalière A06 n’est présente dans ce checkout. L’agrégation/interpolation demeure interdite.
- Le rapport moteur disponible est daté du 7 décembre 2026: 27 granules locales, 432 lignes d’extraction, 16 cellules, 8 dates et **0 série quotidienne qualifiée sur 512**. Ce sont des éléments d’audit locaux, pas des lignes actuelles vérifiées dans PostgreSQL.
- Les fichiers `v3/collectors/earthdata.py`, `v3/collectors/smap_intake.py`, `v3/collectors/capture.py` et `v3/scripts/collect_daily.py`, référencés par les rapports antérieurs, sont absents du checkout. Aucune collecte automatique SMAP n’a donc été exécutée. CMR donne des métadonnées publiques; le téléchargement NSIDC nécessite Earthdata Login. Aucun jeton Earthdata n’est configuré dans l’environnement de cette session.
- Vérification Open-Meteo réelle le 18 décembre: un cycle explicitement demandé à `2026-12-18T12:00Z` répond HTTP 200, avec 96 valeurs horaires, `GMT`/offset 0, °C, %, m/s, W/m² et mm. Le cycle `18:00Z` répond « run not available » à 18:14Z; le cycle précédent a alors plus de six heures et doit être refusé par la règle de fraîcheur. La météo stricte reste donc indisponible sur ce test.

### Validation et état d’exécution

- Maven Java 21 avec Testcontainers sur le socket Colima: **38 tests** (Parcel 29 + Irrigation 9), 0 échec, 0 erreur, 0 ignoré. Le test météo de régression couvre maintenant aussi une réception postérieure au calcul.
- Moteur Python: **29 tests** ciblés passés (15 A08, 14 API), incluant l’abstention sans contrat qualifié et le chemin d’exécution uniquement après qualification.
- `npm run build`: réussi. Angular a répondu HTTP 200 sur `/` et Safari a ouvert `/accueil`.
- Le hash SHA-256 du poids local `model.safetensors` correspond au manifeste gelé (`2f776efe…ab6ce8`). Le redémarrage Colima a réparé les bind mounts `Bad file descriptor`; le moteur existant est sain et détecte les poids. Le poids n’est pas chargé car aucune inférence ne doit être lancée sans données valides.
- Le déploiement Compose complet a échoué deux fois sur la résolution DNS de `quay.io`/Docker CloudFront. Les images Keycloak/RabbitMQ et les nouveaux services ne sont pas démarrés; Angular tourne localement sur le port 4200. Le fichier temporaire de ports évite de toucher PostgreSQL, RabbitMQ et Parcel Service déjà actifs sur l’hôte.
- Aucun utilisateur n’est défini dans le realm Keycloak importé (`users: []`); Keycloak et Gateway ne sont pas disponibles. Le parcours authentifié en navigateur, les tests de deux parcelles, la persistance réelle PostgreSQL de nouvelles données, l’historique et l’inférence réelle n’ont pas été attestés. Aucun Kafka n’est défini dans le Compose actuel; RabbitMQ est le broker utilisé par le code.

### Blocages restants

1. Obtenir le contrat A06 validé qui définit la correspondance SMAP 3-horaire → journalière, la variable, le traitement qualité et la traçabilité. Le fichier/artefact manquant est le collecteur SMAP opérationnel (`v3/collectors/smap_intake.py` et son pipeline `v3/scripts/collect_daily.py`) ainsi que ce contrat de compatibilité; leur comportement ne peut pas être inventé.
2. Fournir l’accès Earthdata Login par un secret local `EARTHDATA_TOKEN` une fois le mode de collecte et le plafond de transfert autorisés. Ne pas transmettre ce jeton dans le dépôt ou les logs.
3. Rétablir la résolution DNS de la VM Colima vers `quay.io` et les registries Docker, puis reconstruire/démarrer les services.
4. Provisionner un compte agriculteur de test et deux parcelles réellement persistées, avec leurs champs agronomiques et mesures IoT valides. La définition realm courante ne contient aucun utilisateur.
5. Après ces prérequis, tester l’inférence complète et consulter ses logs. `operational_inputs_ready` reste `false`; les prédictions/quantiles n’ont pas été calculés. Aucun résultat fictif n’a été utilisé.

## Reprise de décembre 2026 — intégration TimesFM

- V6 ajoute les caractéristiques agronomiques à `parcel`; V7 ajoute `regional_soil_moisture_history`.
- L’endpoint `PATCH /api/v1/parcels/{id}/agronomy` persiste les caractéristiques après validation et contrôle du propriétaire.
- Angular permet désormais de créer ou modifier une parcelle avec ses caractéristiques agronomiques et affiche les champs manquants.
- Le module irrigation récupère la parcelle, ses caractéristiques, les observations SMAP régionales autorisées, les capteurs d’humidité qualifiés, la météo Open-Meteo et les exécutions vérifiées.
- Les données synthétiques ne sont jamais considérées comme opérationnelles. Les données régionales non qualifiées sont refusées par le contrat.
- `IrrigationDataAssemblyService` construit le payload A07 sans fichier JSON utilisateur. `FORECAST` dépend de l’historique SMAP A08 qualifié; les opérations de recommandation ont en plus besoin des entrées météo/capteur requises et validées.

### Sources exactes

| Source | Fichier ou service |
| --- | --- |
| Parcelle et agronomie | `parcel-service` / endpoint `/api/v1/parcels/{id}` |
| SMAP régional | `regional_soil_moisture_history` + `/api/v1/regional-soil-moisture/status` |
| Mesure locale | `sensor-service` / `/api/v1/sensors` et `/api/v1/sensors/{id}/measurements` |
| Météo | `ParcelInsightsService.weather()` / Open-Meteo |
| Irrigation effectuée | `IrrigationExecutionRepository` |
| Moteur réel | FastAPI `/irrigation/*` via RabbitMQ |

### Validation

- Build Angular: réussi.
- Maven Parcel/Irrigation: réussi avec Java 21 et PostgreSQL Testcontainers (`29 + 6` tests).
- Tests du moteur dans son conteneur: les assets sont présents, mais les 70 tests scientifiques restent dépendants du montage `/run/ard-al-khair/protocol.json`; son premier run explicite a échoué après redémarrage du conteneur avec fichier absent/fermé.
- Le moteur actif indique `operational_inputs_ready=false` et les bloqueurs exacts: 0 observation SMAP quotidienne qualifiée sur 512. La météo réelle testée avait un `issue_at` explicite, mais le dernier cycle n’était pas disponible et le cycle précédent avait dépassé la limite de fraîcheur de six heures.
- Parcours navigateur complet: non attesté dans cette reprise, aucun Keycloak ni Angular actif n’était disponible au moment de la validation finale.

**Projet en cours de finalisation.** Les écrans agricoles historiques conservent leurs données de démonstration lorsqu’aucune API n’est sollicitée, tandis que les modules Parcelles, Capteurs, Maladies, Historique et rapports sont reliés au Gateway local. Une prédiction reste une hypothèse du modèle : l’abstention et la confirmation humaine doivent être respectées.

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
docker compose --profile cloud --profile mail-test config --quiet
docker compose --profile cloud --profile mail-test up -d --build --wait
docker compose --profile cloud --profile mail-test ps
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
| API Gateway | http://127.0.0.1:8080 |
| Disease Service | http://127.0.0.1:8087 |
| History Service | http://127.0.0.1:8088 |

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
docker compose --profile cloud --profile mail-test stop
```

Cette commande conserve le volume. Si un port est occupé, identifier le processus avec `Get-NetTCPConnection -State Listen` ou utiliser le script de validation isolée. L’initialisation PostgreSQL et l’import du realm s’effectuent sur une nouvelle instance. Modifier `.env` ne change pas les comptes déjà initialisés. En cas d’échec, vérifier `docker compose ps` puis `docker compose logs --tail 100 postgres keycloak access-service`. Pour une installation qui échoue au téléchargement, vérifier l’accès aux registres npm, Maven et Docker ainsi que les versions locales.

## Travail en équipe

Créer une branche par tâche, vérifier `git status` et `git diff --cached`, pousser la branche avec `git push -u origin feature/ma-tache` puis ouvrir une pull request. Pour repartir d’un `main` propre, exécuter `git switch main` puis `git pull --ff-only`. Pour le prochain parcours d’intégration, convenir du contrat avec le binôme avant de relier l’interface à l’API.

## Choisir le mode de développement

En mode **Angular local**, conserver le démarrage du backend depuis son dossier et lancer `npm.cmd start` depuis le frontend. Le navigateur bénéficie du rechargement automatique.

En mode **Docker complet**, préparer le même fichier d’environnement backend puis, depuis la racine du clone, démarrer les cinq services :

```powershell
docker compose --profile cloud --profile mail-test config --quiet
docker compose --profile cloud --profile mail-test up -d --build --wait
docker compose --profile cloud --profile mail-test ps
Invoke-WebRequest -UseBasicParsing http://127.0.0.1:4200/healthz
Invoke-WebRequest -UseBasicParsing http://127.0.0.1:4200/tableau-de-bord
```

Ouvrir ensuite `http://127.0.0.1:4200/tableau-de-bord` dans le navigateur puis actualiser. Le mode complet a son propre volume PostgreSQL. Les deux modes partagent les mêmes ports hôte et s’utilisent à tour de rôle. Le dépôt utilisé pour le clonage sera l’URL collaborative communiquée après validation de la stratégie Git. Voir le [guide Docker](DOCKER.md) pour les ports et l’arrêt.
