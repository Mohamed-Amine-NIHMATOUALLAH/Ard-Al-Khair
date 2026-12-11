# Guide de déploiement du moteur scientifique

## Préparation

Python compatible : 3.12.
Le projet utilise l’environnement existant, sans création ni copie d’environnement virtuel dans les archives.
Les dépendances sont déclarées dans `pyproject.toml`.

Pour installer les versions verrouillées dans un environnement dédié, installer
d'abord le wheel CPU depuis l'index officiel PyTorch, puis le reste du verrou :

```powershell
python -m pip install --no-deps -r requirements-torch-cpu.txt
python -m pip install -r requirements-runtime.txt
```

Le premier fichier pointe exclusivement sur
`https://download.pytorch.org/whl/cpu`; l'option `--no-deps` est portée par la
commande pour installer seulement le wheel CPU épinglé. Le second fichier
installe la fermeture exacte validée. Pour exécuter les tests, utiliser
`requirements-dev.txt` après la même première étape.

La commande `pip install -r requirements-runtime.txt` suppose donc que la
version exacte `torch==2.15.0+cpu` est déjà installée par le premier fichier;
aucune version de remplacement n'est acceptée.

## Référentiel déployé

Inclure dans le déploiement :

- `src/ard_irrigation/`
- `pyproject.toml`
- `scripts/irrigation_api_demo.py`
- les exemples `a07.v1` et le manifeste OpenAPI.
- les données ou exemples nécessaires à la démonstration.

Ne pas inclure le protocole A06, le modèle, les datasets volumineux ou
l’environnement virtuel dans une archive. Le protocole est conservé localement,
inchangé, et fourni séparément via `ARD_TIMESFM_PROTOCOL_PATH`; ses chemins
personnels historiques interdisent sa publication sans autorisation.

## Chemins actuels

Le protocole A06 est vérifié par son SHA-256 et reste inchangé. Le chemin du
protocole et celui du modèle sont résolus séparément, sans dépendre des chemins
historiques inscrits dans le protocole :

```powershell
$env:ARD_TIMESFM_PROTOCOL_PATH = 'C:\path\to\local\protocol.json'
$env:ARD_TIMESFM_MODEL_DIR = 'C:\path\to\external\timesfm\1d952420fba87f3c6dee4f240de0f1a0fbc790e3'
$env:ARD_DATASET_DIR = 'D:\datasets\Agriculture_Datasets'
```

Les chemins relatifs sont résolus depuis la racine du projet. Les poids et le fichier
`config.json` du modèle sont vérifiés par rapport à
`configs/timesfm_weights_manifest.json` avant le chargement. Les chemins opérationnels
peuvent aussi être définis dans `configs/engine.env.example`. Ne pas modifier le
protocole, ses empreintes, la révision ou le nombre de paramètres.

Le script protégé `scripts/prepare.py` conserve son contenu d'origine. Pour exécuter
la préparation des datasets depuis n'importe quel répertoire courant avec
`ARD_DATASET_DIR`, utiliser `python scripts/prepare_portable.py`.

## Démarrage Windows

Depuis la racine du projet :

```powershell
$env:PYTHONPATH = 'src'
$env:OMP_NUM_THREADS = '2'
$env:OPENBLAS_NUM_THREADS = '2'
& .\.venv-v4-research\Scripts\python.exe -m uvicorn ard_irrigation.api:app --host 127.0.0.1 --port 8000
```

Swagger : `http://127.0.0.1:8000/docs`

Le fichier `docs/integration/irrigation-openapi.json` est la copie intégrable du schéma OpenAPI.

## Conteneur Linux CPU

Le service `irrigation-engine` est défini dans le Compose principal du backend.
Il utilise un seul worker CPU sur `0.0.0.0:8001`, sans publication de port hôte,
et rejoint le réseau interne `backend`. Les poids et le protocole gelé sont des
montages externes en lecture seule. Définir `ARD_TIMESFM_MODEL_DIR` et
`ARD_TIMESFM_PROTOCOL_PATH` dans le fichier `.env` local du moteur, à partir de
`.env.example`, puis lancer depuis la racine du dépôt :

```powershell
docker compose --env-file "Ard Al Khair AI/irrigation-engine/.env" up --build -d irrigation-engine
```

Le protocole contient des chemins personnels historiques : le conserver
localement, ne pas le modifier et ne pas publier le conteneur ni son contenu
sans autorisation. Voir `configs/timesfm_provisioning.manifest.json`.

## Messages AMQP

Le worker Pika partage le processus et le runtime TimesFM de FastAPI. Les six
opérations sont `FORECAST`, `WATER_NEEDS`, `RECOMMENDATION`, `SCHEDULE`,
`RECALCULATE` et `SCENARIOS`. Messages JSON durables sur l'exchange topic
`irrigation.engine`; files durables requests/results/retry/DLQ, prefetch 1,
ACK manuel et publisher confirms. Les retries sont limités à trois tentatives,
les requêtes expirées ou invalides vont en DLQ et `ABSTAINED` reste un résultat
métier valide. Le résultat conserve intégralement le `DashboardResponse` A07.

Contrats versionnés : `Ard Al Khair Backend/contracts/asyncapi/irrigation-v1.asyncapi.json`
et `Ard Al Khair Backend/contracts/json-schema/irrigation/v1/`.
Définir l'utilisateur et le secret RabbitMQ dans le `.env` local ignoré par Git;
ne pas publier de credentials.

## Mode démo et opérationnel

La démonstration synthétique identifie ses données.
La démonstration historique utilise un panneau de développement non constant et ne qualifie aucune fraîcheur opérationnelle.
Le mode opérationnel s’abstient en absence d’entrées qualifiées.
Aucun téléchargement massif, entraînement ou benchmark n’est requis au démarrage.
