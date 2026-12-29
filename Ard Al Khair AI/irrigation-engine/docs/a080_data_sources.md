# A08.0 — Sources, cache et assemblage

## Portée et limites

Ce paquet qualifie des entrées locales pour le contrat `a07.v1`. Il ne collecte pas à l’import, n’appelle aucun équipement et ne remplace ni Spring Boot ni le frontend. Les exemples A08.0 sont synthétiques et ne valident pas une exploitation agricole.

Les limites A06 restent gelées : 512 observations quotidiennes consécutives, horizons TimesFM de 24, 48 et 72 heures, aucun réentraînement et aucune sélection sur 2025.

## État de collecte SMAP dans ce checkout

Les rapports A08 antérieurs nomment des collecteurs `v3/collectors/{capture,earthdata,smap_intake}.py` et `v3/scripts/collect_daily.py`, mais ces fichiers ne sont pas présents dans le dépôt courant. Il n’existe donc aucune commande de collecte SMAP exécutable ni alimentation automatique dans ce checkout. Les références et exemples de commandes V3 des rapports antérieurs ne décrivent pas une fonctionnalité déployée.

La source produit est NASA/NSIDC DAAC `SPL4SMGP`, version 008, DOI `10.5067/T5RUATAQREF8`, à environ 9 km. Les granules inventoriés localement sont au format HDF5; les observations sont à résolution temporelle de trois heures et le besoin A07 correspond à l’humidité volumétrique de la zone racinaire en m³/m³. La correspondance avec les champs natifs, le filtrage qualité et la conversion vers le contrat quotidien ne sont pas fournis dans le checkout. Les liens de granules exigent Earthdata Login. CMR expose les métadonnées publiques via `https://cmr.earthdata.nasa.gov/search/granules.json`; cela ne fournit pas les mesures de granules.

Le rapport historique local dénombre 27 granules HDF5 (4 019 715 289 octets), 432 lignes d’extraction, 16 cellules, huit dates et zéro série journalière qualifiée de 512. Ces nombres ne sont pas un statut PostgreSQL actualisé. Aucun jeton Earthdata n’était configuré pendant la reprise.

L’adaptateur exige un historique quotidien UTC consécutif, mais aucun contrat A06 approuvé de conversion du produit 3-horaire vers cette série n’est présent. A08 refuse explicitement interpolation et agrégation non démontrées. Ne pas télécharger en volume ni alimenter `regional_soil_moisture_history` avant de disposer de la méthode validée, des indicateurs de qualité et des métadonnées de traçabilité.

## Validation locale sans collecte

Depuis la racine du moteur, les deux suites ciblées utilisées pendant la reprise se lancent ainsi:

```shell
PYTHONPATH=src python tests/test_a08_data_sources.py
PYTHONPATH=src python tests/test_irrigation_api.py
```

Les données de ces tests sont des fixtures synthétiques réservées aux tests; elles ne constituent pas une série SMAP opérationnelle. Il n’existe pas actuellement de commande de collecte V3 exécutable dans ce dépôt.

## Assemblage et timestamps

`map_open_meteo_to_a07` conserve les conditions « current » comme estimation de modèle, distincte d’une mesure de station ou de parcelle. Les prévisions horaires deviennent des `A07WeatherRecord` avec `kind="forecast"`. Le rayonnement horaire W/m² est converti en MJ/m² par multiplication par `0,0036`, pour un intervalle d’une heure.

Les champs `issue_at`, `received_at`, `valid_at` et `calculation_at` restent séparés. Si le fournisseur ne fournit pas d’émission fiable, `issue_at` reste `null`; la réception n’est jamais utilisée comme substitut. Une absence d’émission, une réception postérieure au calcul ou une émission périmée bloque la disponibilité opérationnelle stricte.

L’API Open-Meteo documente des métadonnées de cycle (`last_run_initialisation_time`, `last_run_modification_time`, `last_run_availability_time`) dans [Model Updates and Data Availability](https://open-meteo.com/en/docs/model-updates). La même documentation précise qu’elles ne correspondent pas directement au Forecast API lorsqu’il choisit automatiquement « Best Match ». La [Single Runs API](https://open-meteo.com/en/docs/single-runs-api) permet de sélectionner un modèle et un cycle explicites. Le client Parcel Service demande `ecmwf_ifs`, fixe `run` en UTC et utilise la valeur demandée comme `issueAt`; un cycle qui n’est pas encore disponible est refusé. `generationtime_ms` mesure un temps de génération et ne constitue pas un `issue_at`.

## Données synthétiques et promotion

`examples/a080_qualified_data.example.json` contient un historique régional de 512 jours synthétiques accepté uniquement par le garde-fou de contrat; l’exemple interdit explicitement l’usage opérationnel. `examples/a080_unavailable_data_abstention.json` illustre les motifs d’abstention lorsque les sources ou la mesure locale manquent.

Le fait qu’une série passe les validations logicielles ne qualifie ni le produit de données réel ni une décision agricole. La promotion A08.1 exige un identifiant de cellule et une méthode quotidienne démontrée compatibles avec le développement, un historique récent réellement disponible, une émission météo fiable ou un mode strict alternatif explicitement validé, des paramètres métier transmis par le backend et une confirmation humaine persistante.
