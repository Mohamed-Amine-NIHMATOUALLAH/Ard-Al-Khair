# A08.0 — Sources, cache et assemblage

## Portée et limites

Ce paquet qualifie des entrées locales pour le contrat `a07.v1`. Il ne collecte pas à l’import, n’appelle aucun équipement et ne remplace ni Spring Boot ni le frontend. Les exemples A08.0 sont synthétiques et ne valident pas une exploitation agricole.

Les limites A06 restent gelées : 512 observations quotidiennes consécutives, horizons TimesFM de 24, 48 et 72 heures, aucun réentraînement et aucune sélection sur 2025.

## Réutilisation des collecteurs V3

- `v3/collectors/capture.py` archive les réponses Open-Meteo et les métadonnées publiques CMR avec leurs empreintes.
- `v3/collectors/earthdata.py` gère les téléchargements authentifiés et contrôle les reçus, tailles et empreintes.
- `v3/collectors/smap_intake.py` vérifie les granules SPL4SMGP.008, leurs fenêtres temporelles, cellules, mesures et indicateurs qualité.
- `v3/scripts/collect_daily.py` réutilise les extractions si les empreintes des granules, des cellules et de l’extracteur concordent. Les téléchargements SMAP ne sont pas demandés par défaut.
- `src/ard_irrigation/a08_data_assembly.py` refuse les séries régionales qui ne portent pas un contrat quotidien explicitement vérifié. Il n’agrège pas les granules de trois heures et n’interpole aucun jour manquant.

## Commandes PowerShell

À exécuter depuis la racine du dépôt :

```powershell
$python = ".\.venv-v4-research\Scripts\python.exe"
$env:PYTHONPATH = ".deps;v3\.deps;src;."
$env:PYTHONDONTWRITEBYTECODE = "1"
```

### Aide et audit local sans requête réseau

```powershell
& $python -m v3.scripts.collect_daily --help
& $python -m v3.scripts.collect_daily --audit-only --output-root ".\v3\reports\a080-audit"
```

`--audit-only` saute les requêtes météo et CMR. Il peut néanmoins lire les granules locaux et calculer des extractions dans le répertoire de sortie indiqué. Il ne faut pas utiliser `v3\datasets\prospective` comme `--output-root` pour cet audit.

### Collecte météo et catalogue public

```powershell
& $python -m v3.scripts.collect_daily
```

Cette commande effectue des requêtes Open-Meteo pour les 16 cellules V3 et une recherche CMR bornée aux sept derniers jours. Elle écrit dans le cache prospectif partagé. Elle ne télécharge pas de granule SMAP sans `--token-stdin`.

La tâche Windows préexistante `ARD-AL-KHAIR-V36-Weather` est inspectable sans la démarrer :

```powershell
& ".\v3\scripts\check_weather_schedule.ps1"
```

`v3\scripts\start_prospective_collection.ps1` lance une collecte; ne pas le démarrer en plus de la tâche planifiée.

### Téléchargement SMAP authentifié

Le mode `--token-stdin` lit un jeton Earthdata depuis l’entrée standard; ne pas le placer dans une ligne de commande, un fichier de rapport ou un log. Le collecteur sélectionne au plus un granule par exécution, avec un plafond configuré de 160 000 000 octets. Aucun téléchargement authentifié n’a été lancé pendant A08.0. Une autorisation explicite reste nécessaire avant toute récupération volumineuse.

L’inventaire local compte 27 granules HDF5, totalisant 4 019 715 289 octets; leur taille médiane est 141,72 Mio. À titre d’ordre de grandeur non contractuel, 512 granules de cette taille médiane représenteraient 70,86 Gio; huit granules quotidiens pendant 512 jours représenteraient 566,88 Gio. Ces scénarios ne déterminent pas le volume réel : le contrat d’agrégation quotidienne compatible n’est pas encore établi.

### Tests sans collecte réelle

```powershell
$env:PYTHONPATH = "src"
& $python -m unittest discover -s tests -q

$env:PYTHONPATH = ".deps;v3\.deps;src;."
& $python -m unittest discover -s v3\tests -p "test_incremental_collection.py" -v
```

Les tests de fournisseur A08 utilisent des réponses synthétiques. Le test d’intégration `tests\integration\test_open_meteo.py` déclenche une requête réelle et n’est pas requis pour la suite hors ligne.

## Assemblage et timestamps

`map_open_meteo_to_a07` conserve les conditions « current » comme estimation de modèle, distincte d’une mesure de station ou de parcelle. Les prévisions horaires deviennent des `A07WeatherRecord` avec `kind="forecast"`. Le rayonnement horaire W/m² est converti en MJ/m² par multiplication par `0,0036`, pour un intervalle d’une heure.

Les champs `issue_at`, `received_at`, `valid_at` et `calculation_at` restent séparés. Si le fournisseur ne fournit pas d’émission fiable, `issue_at` reste `null`; la réception n’est jamais utilisée comme substitut. Une absence d’émission, une réception postérieure au calcul ou une émission périmée bloque la disponibilité opérationnelle stricte.

L’API Open-Meteo documente des métadonnées de cycle (`last_run_initialisation_time`, `last_run_modification_time`, `last_run_availability_time`) dans [Model Updates and Data Availability](https://open-meteo.com/en/docs/model-updates). La même documentation précise qu’elles ne correspondent pas directement au Forecast API lorsqu’il choisit automatiquement « Best Match ». La [Single Runs API](https://open-meteo.com/en/docs/single-runs-api) permet de sélectionner un cycle explicite, mais le collecteur V3 courant n’épingle pas un modèle et un cycle. `generationtime_ms` mesure un temps de génération et ne constitue pas un `issue_at`.

## Données synthétiques et promotion

`examples/a080_qualified_data.example.json` contient un historique régional de 512 jours synthétiques accepté uniquement par le garde-fou de contrat; l’exemple interdit explicitement l’usage opérationnel. `examples/a080_unavailable_data_abstention.json` illustre les motifs d’abstention lorsque les sources ou la mesure locale manquent.

Le fait qu’une série passe les validations logicielles ne qualifie ni le produit de données réel ni une décision agricole. La promotion A08.1 exige un identifiant de cellule et une méthode quotidienne démontrée compatibles avec le développement, un historique récent réellement disponible, une émission météo fiable ou un mode strict alternatif explicitement validé, des paramètres métier transmis par le backend et une confirmation humaine persistante.
