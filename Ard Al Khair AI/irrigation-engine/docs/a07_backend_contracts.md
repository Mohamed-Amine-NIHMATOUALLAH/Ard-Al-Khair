# A07 — Contrats scientifiques pour l’intégration A08

Ce document décrit des opérations préparatoires. Aucun serveur HTTP, route FastAPI, service Spring Boot ou écran Angular n’est créé par A07. Les fonctions Python sont appelables localement et ne gèrent ni authentification, ni autorisations, ni persistance métier, ni notifications.

**Mise à jour d’intégration A08.1 :** le service scientifique FastAPI décrit
maintenant les neuf opérations proposées ci-dessous sous le contrat `a07.v1`.
La documentation de lancement, le schéma OpenAPI et les clarifications de
portée des données sont maintenus dans
[`docs/irrigation_fastapi.md`](./irrigation_fastapi.md). Les scénarios renvoient
une dose recommandée séparément de tout apport `simulated_application`;
ce dernier n’est jamais un historique d’irrigation réelle. Une intégration
Spring Boot doit préserver cette distinction et demander une confirmation
humaine avant toute modification d’un plan.

## Contrats de données

Les types `A07CalculationRequest`, `A07RequestContext`, `A07AgronomicInput`, `A07SoilMoistureObservation`, `A07WeatherRecord` et `A07IrrigationRecord` définissent le contrat d’entrée; `validate_request_context` valide les identifiants, les coordonnées, le mode et les dates sans inventer les paramètres agronomiques absents. L’historique d’irrigation réel doit être explicitement fourni (une liste vide signifie qu’aucune irrigation n’est déclarée); une valeur absente déclenche l’abstention. Chaque enregistrement non vide doit correspondre à un événement `COMPLETED`, porter un `completion_event`, une date, un `available_at`, une parcelle, une source et une dose nette; `available_at` ne peut précéder la date d’application, et `calculation_at` doit être fourni pour vérifier qu’il était déjà disponible à l’heure de calcul. Un plan `CONFIRMED` n’est pas un apport réalisé : l’adaptateur le refuse et s’abstient au lieu de l’intégrer au bilan. Le backend transforme uniquement les opérations terminées de l’historique d’audit; il ne convertit pas une dose brute en dose nette sans efficacité qualifiée. Le schéma de sortie est `a07.v1` (`src/ard_irrigation/a07_contracts.py`). Une réponse complète conserve toujours les sections `metadata`, `parcel_context`, `current_conditions`, `soil_moisture_history`, `soil_moisture_forecast`, `evapotranspiration_series`, `precipitation_series`, `water_needs_series`, `irrigation_threshold`, `recommendation`, `planning_proposal`, `recalculation`, `scenario_comparison`, `model_information`, `data_quality`, `warnings` et `limitations`.

Les dates d’inférence sont des timestamps UTC ISO 8601. Les dates agronomiques de bilan sont des dates calendaires ISO 8601. Les humidités sont en `m3/m3`, ET0/ETc et les doses en `mm` ou `mm/day` selon le champ, les volumes en `m3` ou `m3/ha`, et les débits en `m3/h`. Les valeurs indisponibles sont `null`; `NaN` et `Infinity` font échouer la sérialisation. La mesure racinaire locale de parcelle doit rester distincte de l’historique SMAP régional; la démonstration le montre sous `current_conditions.parcel_rootzone_measurement`.

Le contrat TimesFM accepte exactement 512 observations quotidiennes **régionales** comportant `observation_date`, `available_at`, `soil_moisture_rootzone_m3_m3`, `unit="m3/m3"`, `source` et `measurement_scope="regional"`. `calculation_at` est obligatoire. Une mesure racinaire locale reste un autre champ d’entrée, de provenance `local_measurement`, et n’est jamais remplacée par SMAP.

## Opérations REST proposées

| Endpoint proposé | Fonction scientifique appelée | Entrées principales | Sorties principales | Unités | Erreurs / abstentions | Python | Spring Boot | Angular |
|---|---|---|---|---|---|---|---|---|
| `GET /irrigation/health` | Contrôle d’intégration A08 (à écrire côté service) | Aucun | État du service et dépendances locales | — | Modèle ou protocole local absent; ne pas lancer de téléchargement | Exposer un contrôle local non mutatif | Orchestration de santé et disponibilité | État de service |
| `GET /irrigation/model-info` | Métadonnées de `TimesFMAdapter.protocol` | Aucun | Modèle, révision, horizons, limites et empreinte protocole | jours, heures, `m3/m3` | Protocole invalide ou empreinte différente | Charger des métadonnées locales vérifiées | Endpoint, cache et autorisation | Afficher version et limites |
| `GET /irrigation/data-status` | Qualification de données V3 + contrat A07 | Références de parcelle et dates d’acquisition | Disponibilité, âge, source, couverture spatiale et abstention | heures, jours, unités sources | Données manquantes, hors délai ou non représentatives | Qualifier les valeurs reçues, sans collecte implicite | Résoudre les sources et l’état métier | Afficher qualité et avertissements |
| `POST /irrigation/forecast` | `TimesFMAdapter.forecast_batch` | `calculation_at`, 512 jours régionaux, provenance | Origine, 24/48/72 h, Q10/Q50/Q90, sorties brutes et limites | `m3/m3` | Contexte invalide, date future/manquante, unité incorrecte, empreinte/configuration ou modèle indisponible | Inférence CPU locale, aucune mutation des poids | Autoriser, tracer requête et réponse | Graphique observé/prévu et quantiles |
| `POST /irrigation/water-needs` | `science.calculate_water_needs` et bilan FAO-56 existant | Mesure racinaire parcellaire, culture/stade, sol, ET0, pluie, historique d’irrigation | TAW/RAW, déficit, ETc, bilan et besoin journalier | mm, mm/day | Mesure locale, flux journalier ou paramètres indispensables absents | Calcul agronomique conditionnel avec unités et hypothèses | Enrichir les paramètres métier qualifiés | Courbe ET0/ETc et déficit |
| `POST /irrigation/recommendation` | `recommendation_from_snapshot` | Entrées water-needs, mode, qualité et prévision informative | Six états, priorité déterministe, doses, volume, durée, raison et confirmation requise | mm, m3/ha, m3, minutes | `INSUFFICIENT_DATA` ou `LOW_CONFIDENCE`; jamais d’autorisation automatique | Proposition conditionnelle, aucune commande équipement | Confirmation humaine, droits et notifications | Carte de recommandation et limites |
| `POST /irrigation/schedule` | `planning.propose_schedule` | Recommandation, créneaux explicitement fournis, débit, restrictions, eau disponible | Date agronomique, créneau compatible, quantités, contraintes et validité | ISO 8601, mm, m3, minutes | Pas de créneau fourni/compatible, date passée, limite dépassée | Proposition sans persistance; n’invente aucun créneau | Persister proposition, concurrence, confirmation et refus | Accepter/refuser, afficher créneau |
| `POST /irrigation/recalculate` | `recalculate_snapshot` (`resolve_forecast_action` + `recalculate_recommendation`) | Ancienne recommandation/plan, anciennes/nouvelles entrées, nouvelles observations/météo, seuils explicites | Réutilisation/recalcul du forecast, champs modifiés, importance et révision proposée | jours, mm, m3 | Seuils manquants, identité invalide, nouvelles données non qualifiées | Comparer sans modifier le plan existant | Déclenchement 6/12/24 h, historique et notification | Comparer ancienne et nouvelle proposition |
| `POST /irrigation/scenarios` (préparatoire) | `scenario_comparison.compare_scenarios` | État racinaire, alternatives explicites et hypothèses | Bilan indépendant par scénario, déficit, dose et volumes | mm, m3 | Hypothèses ou entrées manquantes | Comparaison déterministe, aucune économie/rendement inventé | Autoriser et conserver la demande de simulation | Tableau de comparaison |

### Codes d’erreur préparatoires

- `INVALID_INPUT`: type, plage, unité, ordre ou date incorrects.
- `MISSING_DATA`: historique, météo, paramètre racinaire ou provenance requis absent.
- `STALE_DATA`: limite de disponibilité confirmée dépassée.
- `LOW_CONFIDENCE`: qualité, représentativité locale ou scénarios insuffisants.
- `MODEL_UNAVAILABLE`: poids TimesFM locaux, dépendance ou protocole indisponible.
- `NO_COMPATIBLE_SLOT`: aucun créneau fourni ne satisfait les contraintes.
- `REVISION_REQUIRES_CONFIRMATION`: proposition différente d’un plan existant.

Une erreur de calcul n’est jamais convertie en succès ou en valeur par défaut. `qualification.assess_a07_freshness` rapporte séparément l’âge de l’émission météo, le délai de réception, l’âge de l’observation SMAP et son délai de réception. Les limites confirmées restent 6 h pour l’émission/réception météo et 168 h pour l’âge de l’observation SMAP; elles ne sont pas étendues par A07. Une prévision météo reçue après `calculation_at` est rejetée. ERA5-Land reste de la réanalyse historique, pas une source de prévision opérationnelle.

La révision requiert obligatoirement `date_change_days`, `volume_change_m3` et `dose_change_mm` dans `significance_thresholds`; aucun seuil de production implicite n’est fourni. Une modification de décision est toujours significative. La fonction pure ne modifie jamais un plan; l’acceptation d’une révision appartient au backend.

## Cycle de vie métier futur

| Statut | Sens | Transitions à permettre | Responsable |
|---|---|---|---|
| `PROPOSED` | Suggestion scientifique ou manuelle non confirmée | `PENDING_CONFIRMATION`, `CANCELLED`, `EXPIRED` | Python produit la proposition; backend crée l’objet |
| `PENDING_CONFIRMATION` | En attente de décision humaine | `CONFIRMED`, `CANCELLED`, `EXPIRED` | Backend |
| `CONFIRMED` | Plan accepté, pas encore exécuté | `IN_PROGRESS`, `REVISION_REQUIRED`, `CANCELLED`, `EXPIRED` | Backend |
| `REVISION_REQUIRED` | Une nouvelle proposition diffère du plan conservé | `PENDING_CONFIRMATION`; l’ancien plan reste inchangé | Python signale; backend versionne |
| `SUPERSEDED` | Ancienne version remplacée après confirmation explicite | Terminal | Backend |
| `CANCELLED` | Annulation explicitement enregistrée | Terminal | Backend |
| `IN_PROGRESS` | Irrigation effectivement commencée | `COMPLETED`, `CANCELLED` | Backend / donnée terrain |
| `COMPLETED` | Quantité réellement apportée déclarée ou mesurée | Terminal, corrections via nouvel événement audité | Backend |
| `EXPIRED` | Proposition ou plan non valide après son échéance | Terminal; nouvelle proposition distincte | Backend |

Une recommandation n’est pas une planification confirmée; une planification confirmée n’est pas une irrigation réalisée. Chaque révision doit conserver les versions antérieures et exiger une nouvelle confirmation. Les transitions, transactions, concurrence, droits d’accès et notifications restent hors du moteur scientifique.

`propose_schedule(..., desired_window=...)` conserve séparément `agronomic_recommended_date` et la date sélectionnée dans `recommended_date`. Un avancement ou report n’est possible que dans une fenêtre calendaire fournie explicitement et avec un créneau disponible qui satisfait les contraintes; aucun créneau ni horizon journalier n’est inventé.

## Commandes locales

Depuis la racine du projet, avec l’environnement existant :

```powershell
$python = '.\.venv-v4-research\Scripts\python.exe'
$env:PYTHONPATH = 'src'
$env:OMP_NUM_THREADS = '2'
$env:OPENBLAS_NUM_THREADS = '2'
& $python scripts/a07_demo.py --output-dir examples
& $python -m unittest discover -s tests -p 'test_a07.py' -v
```

La démonstration utilise un historique régional synthétique et une mesure racinaire parcellaire synthétique séparée. Elle ne contacte aucun service et ne représente pas une validation opérationnelle.
