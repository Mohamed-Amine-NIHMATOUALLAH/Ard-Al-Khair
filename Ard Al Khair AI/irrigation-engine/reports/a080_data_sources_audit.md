# A08.0 — Audit des sources de données et préparation opérationnelle

**Statut : PARTIAL — intégration bloquée, validation opérationnelle non acquise.**  
**Instant du dernier cycle source observé : 2026-12-07 23:46 UTC.**

## Résumé décisionnel

Les collecteurs V3 existent et sont réutilisables : catalogue CMR, téléchargement Earthdata authentifié, extraction SMAP L4, capture Open-Meteo et cache d’extractions contrôlé par empreintes. La tâche Windows préexistante `ARD-AL-KHAIR-V36-Weather` a achevé pendant l’audit un cycle météo/catalogue : 16 captures météo nouvelles, catalogue CMR HTTP 200 avec 33 éléments, 27 extractions SMAP réutilisées, 432 lignes pour 16 cellules, aucun nouveau granule SMAP téléchargé et aucune erreur rapportée. Je n’ai pas démarré ni modifié cette tâche.

La collecte météo réelle est donc disponible, mais l’horodatage fiable d’émission n’est pas présent. Le cache SMAP local est exploitable pour ses observations régionales historiques, mais il contient des passages L4 de trois heures, pas 512 observations quotidiennes contiguës qualifiées. La dernière observation locale finit le 28 novembre à 00:00 UTC; elle avait déjà environ 239,8 heures au dernier cycle météo, au-delà de la limite configurée de 168 heures. Le catalogue CMR publiait des granules jusqu’au 5 décembre; aucun de ceux-ci n’a été téléchargé.

**Aucun téléchargement massif, entraînement, benchmark volumineux, changement frontend/backend ou accès à un secret Earthdata n’a eu lieu.**

## Intégrité scientifique

- Protocole A06 gelé : SHA-256 `dc3a69d6f427a637653a64bc4f49228bfd33eaa6a3997a713bce4a3a795c6533` — conforme.
- Poids TimesFM 2.5 : 925 181 104 octets, SHA-256 `2f776efe6245e42b24bc4153ffdf61810140210e4bd3b01fb21f7aa779ab6ce8` — conforme.
- SMAP 2025 réservé : SHA-256 `5d1ef43da52e7764eaf081134e1c89f1d05529940a994f38d7eff479d8904104` — conforme; identité historique toujours non démontrée et aucune sélection sur ce jeu.
- Les 1 992 empreintes protégées du manifeste A06 concordent : 1 992 correspondances, 0 fichier manquant, 0 divergence.
- Contexte TimesFM maintenu à 512 jours et horizons 24/48/72 heures; aucun poids ni paramètre modifié.

## Sources SMAP et disponibilité temporelle

### Composants retrouvés et réutilisés

| Composant | Responsabilité | Conclusion |
|---|---|---|
| `v3/collectors/earthdata.py` | Téléchargement NSIDC authentifié; vérification de taille, reçus, MD5/SHA-256 | Disponible; téléchargement non exercé faute d’autorisation/jeton |
| `v3/collectors/smap_intake.py` | Validation de SPL4SMGP.008, fenêtre temporelle, cellule, mesures et qualité | Réutilisable |
| `v3/collectors/capture.py` | Recherche CMR et archivage des réponses météo/catalogue | Réutilisable; CMR réellement interrogé par la tâche existante |
| `v3/scripts/collect_daily.py` | Orchestration, cache d’extraction, reconstruction d’historique et agrégat prospectif | Réutilisable; le téléchargement SMAP est optionnel |
| `v3/dataset.py` | Jointures prospectives et qualification des fenêtres 24/48/72 h | Réutilisable pour l’analyse V3; pas un historique TimesFM quotidien |

### Inventaire qualifié

- Cache local : 27 fichiers HDF5, 4 019 715 289 octets au total; taille médiane 141,72 Mio.
- Extractions vérifiées : 432 lignes, 16 cellules, qualité racinaire `in_range` sur 432 lignes; 27 instants/granules, répartis sur 8 dates calendaires.
- Dernière observation locale : fin `2026-11-28T00:00:00Z`; réception du granule correspondant `2026-11-30T13:03:32.972140Z`; insertion fournisseur `2026-11-29T18:06:32.260Z`.
- Âge de cette dernière observation au cycle météo du `2026-12-07T23:46:54Z` : environ 239,8 heures, contre 168 heures maximum.
- Recherche CMR du cycle observé : HTTP 200, 33 résultats sur la fenêtre interrogée; fin d’observation la plus récente `2026-12-05T00:00:00Z`. Le statut `new_smap_granule` reste nul et `smap_download_requested=false`.
- La série prospective admissible pour TimesFM est **0/512 jours**. Le nombre exact de jours manquants par cellule ne peut pas être certifié : la correspondance avec les séries A06 et la méthode d’agrégation journalière ne sont pas démontrées. Les mesures de trois heures ne sont ni moyennées ni interpolées.
- Le jeu historique R03-E contient des lignes journalières 2020–2025, notamment 2 370 310 lignes SMAP pour 2025, mais ses métadonnées n’établissent pas l’identité du produit/version, la méthode de calcul journalier et la correspondance de cellule nécessaires pour le joindre au cache V3. Il reste protégé et n’est pas utilisé comme donnée opérationnelle.
- Le moniteur de qualité daté du 3 décembre mentionne 682 lignes opérationnelles, mais son statut est `not_demonstrated`; il ne prouve ni représentativité, ni couverture quotidienne, ni compatibilité avec le contexte A06.

### Ordre de grandeur d’une récupération

Aucune récupération n’a été lancée. À partir de la médiane mesurée des 27 granules locaux :

| Hypothèse illustrative | Nombre de granules | Volume médian approximatif |
|---|---:|---:|
| Un granule par jour pendant 512 jours | 512 | 70,86 Gio |
| Huit granules de trois heures par jour pendant 512 jours | 4 096 | 566,88 Gio |

Ce ne sont pas des devis de transfert : le produit et l’agrégation compatibles doivent d’abord être identifiés. Le collecteur est plafonné à 160 000 000 octets et à un granule par exécution. Toute stratégie de récupération de cette taille requiert une estimation CMR ciblée, une méthode quotidienne approuvée et une autorisation explicite.

## Open-Meteo

- Une capture réelle récente est archivée avec HTTP 200; la tâche préexistante a créé 16 nouvelles captures pour 16 cellules.
- La capture conserve 168 valeurs horaires non nulles pour température, humidité relative, vent, rayonnement solaire, précipitations et ET0; elle contient aussi les séries journalières de sept jours. Les unités retournées sont °C, %, m/s, W/m² et mm selon les champs.
- Fuseau retourné : `Africa/Casablanca`, abréviation `GMT`, décalage UTC zéro.
- `model` est nul; `issue_at`/`issued_at` sont absents. `generationtime_ms` est présent, mais ne constitue pas un temps d’émission de prévision.
- Les champs « current » sont des estimations de modèle, pas des mesures de station ou de parcelle.
- Les timestamps de l’adaptateur restent distincts : `issue_at`, `received_at`, `valid_at`, `calculation_at`. À défaut d’émission fiable, `issue_at=null`; la réception n’est jamais utilisée comme substitut.
- La documentation officielle Open-Meteo décrit `last_run_initialisation_time`, `last_run_modification_time` et `last_run_availability_time`, mais précise que ces métadonnées ne correspondent pas directement au Forecast API lorsqu’il utilise « Best Match ». La Single Runs API offre un cycle explicite, mais le collecteur V3 n’épingle pas un modèle/cycle. Le blocage strict est donc maintenu.
- La compatibilité UTC/GMT est corrigée : l’alias n’est accepté que si les deux métadonnées indiquent UTC/GMT, le décalage retourné est nul et le fuseau demandé est à décalage nul sur toutes les dates concernées. Les sorties reprennent le fuseau demandé.

## Corrections et contrat A07

1. Ajout de `src/ard_irrigation/a08_data_assembly.py` :
   - qualification stricte de 512 lignes régionales ordonnées et quotidiennes, unités `m3/m3`, cellule/résolution constantes, contrôle qualité, provenance et disponibilité avant calcul;
   - blocage explicite en cas de doublon, trou journalier, donnée périmée ou contrat produit/agrégation non vérifié;
   - mesure racinaire locale conservée séparément de `calculation_request.soil_moisture`;
   - météo observée estimée par modèle séparée des lignes de prévision; `issue_at=null` bloque la recommandation opérationnelle stricte;
   - validation des paramètres agronomiques et des apports réellement terminés;
   - `schema_version="a07.v1"`, confirmation humaine requise et actuation automatique interdite.
2. `WeatherNormalizer` conserve la réception, l’émission, la validité et le calcul séparément; l’alias UTC/GMT est contrôlé et normalisé vers le fuseau demandé.
3. `map_open_meteo_to_a07` convertit le rayonnement horaire W/m² en MJ/m² sur une heure (`× 0,0036`) et conserve les valeurs manquantes comme nulles.
4. Les explications et avertissements agriculteur de l’enveloppe A07 sont en français; les codes de motif restent stables.
5. Aucun calcul agronomique validé, modèle neuronal, poids ou jeu scientifique protégé n’a été modifié.

## Tests

| Exécution | Résultat |
|---|---:|
| `python -m unittest discover -s tests -q` | 81 réussis |
| V3.13 : FAO56 indépendant, bilan hydrique, qualification et décision | 32 réussis |
| V3 météo stabilité (fixtures simulées) | 9 réussis |
| V3 cache `test_incremental_collection.py` | 1 réussi |
| Total de ces exécutions | 123 réussis, 0 échec |

Les 85 tests du socle A07 documentés précédemment (11 A07, 18 scénarios, 9 pipeline, 15 V2 et 32 V3.13) sont inclus dans ces exécutions. Les 15 nouveaux tests A08 sont inclus dans les 81 tests du package. Les erreurs fournisseurs des tests A08 sont simulées; le cycle planifié observé est la seule vérification réelle Open-Meteo/CMR de cette étape. Aucune nouvelle requête directe n’a été lancée et le test d’intégration Open-Meteo live n’a pas été exécuté.

## Limitations et responsabilités transférées

### Backend — différé

- Fournir les coordonnées/parcelle, superficie, culture/stade, sol, profondeur racinaire, Kc, débit, efficacité, méthode et créneaux, avec provenance et valeurs nulles explicites.
- Fournir une mesure racinaire locale qualifiée et l’historique des irrigations réellement terminées; un plan confirmé ne vaut pas exécution.
- Choisir et prouver le produit, la cellule et la méthode quotidienne compatibles avec A06 avant tout assemblage historique.
- Transmettre des cycles météo fiables ou maintenir l’abstention stricte; conserver réception et émission distinctes.
- Persister les propositions/révisions et exiger une nouvelle confirmation humaine. Aucun déclenchement d’équipement n’est autorisé.

### Frontend — différé

- Afficher unités, source, échelle régionale/parcelle, validité, fraîcheur, qualité et limites.
- Présenter les valeurs nulles et les abstentions sans valeurs de remplacement; afficher la distinction observation/estimation/prévision.
- Afficher les comparaisons, propositions et révisions en conservant l’ancienne planification et en demandant confirmation.

## Indicateurs et critères A08.1

| Indicateur | Valeur | Motif |
|---|---|---|
| `scientific_software_ready` | `true` | Contrats, contrôles et tests logiciels locaux disponibles; validation agricole non impliquée |
| `integration_ready` | `false` | Pas de série SMAP quotidienne actuelle qualifiée, pas d’`issue_at` météo fiable et pas de branchement backend |
| `operationally_validated` | `false` | Pas de qualification de terrain indépendante ni d’évaluation scientifique opérationnelle complète |

Conditions d’entrée A08.1 : établir la compatibilité produit/cellule/agrégation avec les données A06; demander des tailles CMR exactes et une autorisation avant téléchargement; produire une série réellement récente de 512 jours; obtenir une émission météo fiable ou définir une règle stricte alternative validée; brancher les données métier via le backend; couvrir les nulls/abstentions et la confirmation côté frontend; maintenir la validation indépendante comme condition séparée.

La matrice exhaustive, ses champs JSON, fonctions et tests se trouve dans `reports/a080_requirements_update.csv`. Les exemples et commandes sont décrits dans `docs/a080_data_sources.md`.
