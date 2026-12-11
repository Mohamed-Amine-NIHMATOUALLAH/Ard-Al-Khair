# Service scientifique ARD AL KHAIR

## Lancement local sous PowerShell

Depuis la racine du projet, avec l’environnement existant :

```powershell
$python = '.\.venv-v4-research\Scripts\python.exe'
$env:PYTHONPATH = 'src'
$env:OMP_NUM_THREADS = '2'
$env:OPENBLAS_NUM_THREADS = '2'
& $python -m uvicorn ard_irrigation.api:app --host 127.0.0.1 --port 8000
```

La documentation Swagger est disponible sur `http://127.0.0.1:8000/docs`, ReDoc sur
`http://127.0.0.1:8000/redoc` et le schéma OpenAPI sur
`http://127.0.0.1:8000/openapi.json`. Le service écoute uniquement sur l’interface
locale par défaut; l’exposition réseau et l’authentification relèvent du backend.
La racine `http://127.0.0.1:8000/` redirige vers Swagger.

## Routes

| Méthode | Route | Fonction |
|---|---|---|
| GET | `/` | Redirection vers Swagger |
| GET | `/irrigation/health` | Santé du processus et indicateurs de préparation distincts |
| GET | `/irrigation/model-info` | Protocole gelé, version, paramètres, horizons et disponibilité locale des poids |
| GET | `/irrigation/data-status` | Dernier état A08.0 documenté; ne démarre aucune collecte |
| POST | `/irrigation/forecast` | TimesFM 2.5 régional, Q10/Q50/Q90, 24/48/72 h |
| POST | `/irrigation/water-needs` | Calcul FAO-56 existant : TAW, RAW, ET0, ETc et bilan journalier |
| POST | `/irrigation/recommendation` | Proposition conditionnelle, doses, volumes et durée |
| POST | `/irrigation/schedule` | Recherche d’un créneau explicitement fourni; aucune persistance |
| POST | `/irrigation/recalculate` | Recalcul différentiel et proposition de révision sans modifier l’ancien plan |
| POST | `/irrigation/scenarios` | Comparaison déterministe de scénarios FAO-56 |

Les réponses scientifiques utilisent l’enveloppe JSON `a07.v1`. Les erreurs de
validation sont structurées et leurs messages sont en français. Aucune route ne
commande d’équipement.

## Modes et données

`calculation_request` respecte le contrat `a07.v1`. Son champ
`context.mode` est `simulation`, `historical` ou `operational`.

- **Simulation / historique :** les résultats sont marqués dans `metadata` comme
  synthétiques ou historiques. Une simulation n’est jamais présentée comme une
  recommandation agricole réelle. Une mesure racinaire locale reste distincte
  des observations régionales SMAP. Quand l’historique est fourni, les
  observations apparaissent dans `soil_moisture_history`; les prévisions restent
  séparées dans `soil_moisture_forecast`.
- **Opérationnel :** le service vérifie l’état source A08.0 et les critères A08 de
  provenance, fraîcheur, unités et horodatages. Avec l’état actuel (0/512 jours
  SMAP quotidiens qualifiés, cache SMAP périmé, `issue_at` météo absent), les
  routes de décision renvoient une abstention explicite.

Le corps POST inclut, en complément de `calculation_request`, les champs
facultatifs `field_rootzone_measurement`, `regional_history_contract`,
`irrigation_history_verified`, `effective_rain_mm_by_date`, `forecast` et
`metadata`. Le contrat agricole local n’est pas ajouté à l’historique SMAP. La
pluie brute reste séparée de la pluie efficace; si une précipitation positive
n’a pas de pluie efficace fournie, elle n’est pas assimilée implicitement à une
pluie efficace. Une pluie brute nulle peut être traitée comme une entrée
efficace nulle.

`irrigation_threshold.volumetric_threshold_m3_m3` est le seuil racinaire calculé
à partir des capacités au champ et au point de flétrissement permanent, ainsi
que de la fraction de déplétion : `theta_FC - p * (theta_FC - theta_PWP)`.
Ce seuil agronomique n’est pas une observation d’humidité. Sans mesure racinaire
locale, `current_conditions.rootzone_moisture_m3_m3` reste `null`; une valeur
SMAP régionale n’y est jamais copiée.

Dans `scenario_comparison`, `recommended_net_dose_mm` et
`recommended_water_volume_m3` décrivent une recommandation calculée.
`simulated_application` décrit séparément l’apport hypothétique du scénario.
Pour `no_additional_irrigation`, ses doses et son volume simulé valent zéro,
même si le bilan recommande une irrigation. Les scénarios hypothétiques ne sont
pas ajoutés à `irrigation_history` et ne sont jamais qualifiés comme des apports
réellement effectués. Ceux-ci doivent toujours être des événements `COMPLETED`
datés et traçables.

TimesFM est instancié à la demande et ses poids locaux ne sont chargés qu’une
fois par processus. Le cache mémoire est borné à 64 historiques et utilise leur
empreinte de valeurs **et** de provenance/cellule. Une prévision valide est
réutilisée; une prévision expirée sans nouvelle observation mène à une
abstention, pas à une inférence répétée sur les mêmes données. Un changement
météo/agronomique ne modifie pas l’identité de l’historique TimesFM.

Les exemples JSON des neuf opérations se trouvent dans `examples/api/`. Ils sont
reproductibles à partir des fixtures synthétiques existantes :

```powershell
$env:PYTHONPATH = 'src'
& .\.venv-v4-research\Scripts\python.exe scripts\irrigation_api_demo.py --write-examples
```

Pour exécuter le parcours de démonstration complet, y compris une inférence
TimesFM CPU hors ligne sur les fixtures synthétiques :

```powershell
$env:PYTHONPATH = 'src'
$env:OMP_NUM_THREADS = '2'
& .\.venv-v4-research\Scripts\python.exe scripts\irrigation_api_demo.py
```

Pour exécuter TimesFM sur un historique non constant du jeu de développement
existant, sans collecte ni modification du dataset :

```powershell
$env:PYTHONPATH = 'src'
$env:OMP_NUM_THREADS = '2'
& .\.venv-v4-research\Scripts\python.exe scripts\irrigation_api_demo.py --historical-timesfm
```

Cette démonstration est marquée `historical`, utilise une grille et une période
développement explicitement tracées et n’est pas opérationnelle. Le panneau ne
fournit pas l’heure de réception de chaque observation; l’heure de disponibilité
du fichier sert uniquement à exécuter le rejeu hors ligne et ne qualifie jamais
la fraîcheur des données.

## Responsabilités Spring Boot

- Authentification, autorisation et exposition réseau sécurisée.
- Exploitations, parcelles, cultures et transmission des entrées métier.
- Persistance des planifications, révisions et historiques d’irrigations
  effectivement réalisées. Ne jamais enregistrer un `simulated_application`
  comme un apport effectué; seuls les événements `COMPLETED` vérifiés sont des
  entrées d’historique.
- Notifications et déclenchements périodiques à 6, 12 ou 24 heures.
- Conservation des plans confirmés et enregistrement de la nouvelle confirmation
  humaine avant toute modification.
- Tests HTTP d’intégration depuis le backend; le backend ne doit jamais traiter
  une prévision informative comme une autorisation d’irrigation.

## Responsabilités Angular

Afficher les unités, la provenance, la portée régionale/parcelle, la fraîcheur,
la qualité, les valeurs nulles, les abstentions, les limites du modèle et la
distinction entre observation et prévision. Afficher les scénarios, propositions
et révisions en conservant l’ancien plan et en demandant confirmation explicite.

L’état `integration_ready=true` signifie que le service Python, son OpenAPI et
ses contrats sont testés localement; il ne prétend pas que Spring Boot ou
Angular sont déjà branchés. `operationally_validated` reste indépendant et vaut
`false`.
