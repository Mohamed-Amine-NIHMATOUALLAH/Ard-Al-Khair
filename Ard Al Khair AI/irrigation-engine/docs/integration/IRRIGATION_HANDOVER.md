# Handover du moteur ARD AL KHAIR

## Statut

- API : `FastAPI`, version applicative `1.0.0`, contrat JSON `a07.v1`.
- TimesFM : révision gelée `1d952420fba87f3c6dee4f240de0f1a0fbc790e3`, 231 289 280 paramètres.
- Contexte : 512 observations quotidiennes.
- Horizons : 24, 48 et 72 heures.
- FAO-56 : moteur existant conservé.
- `scientific_software_ready=true`
- `integration_ready=true` pour le service scientifique local.
- `operationally_validated=false`

## Endpoints

Les définitions HTTP, les modèles Pydantic, les codes et les réponses sont décrits dans `irrigation-openapi.json`.

| Endpoint | Méthode | Responsabilité |
|---|---|---|
| `/` | GET | Redirection locale vers Swagger |
| `/irrigation/health` | GET | Santé du processus et indicateurs séparés |
| `/irrigation/model-info` | GET | Métadonnées TimesFM locales |
| `/irrigation/data-status` | GET | État opérationnel documenté, sans collecte |
| `/irrigation/forecast` | POST | Prévision régionale TimesFM |
| `/irrigation/water-needs` | POST | Besoins FAO-56 et bilan hydrique |
| `/irrigation/recommendation` | POST | Recommandation conditionnelle |
| `/irrigation/scenarios` | POST | Comparaison hypothétique |
| `/irrigation/schedule` | POST | Proposition de créneau |
| `/irrigation/recalculate` | POST | Recalcul et proposition de révision |

## Règles fondamentales

- FastAPI reste un service scientifique interne.
- Aucun endpoint ne déclenche d’équipement.
- Une recommandation n’est pas une autorisation automatique.
- Toute révision significative conserve l’ancien plan et exige une confirmation humaine.
- Une planification confirmée n’est pas une irrigation réalisée.
- Les irrigations réelles proviennent uniquement d’événements `COMPLETED` vérifiés.
- Les champs `simulated_application` des scénarios sont hypothétiques.
- Les données historiques ou synthétiques doivent être visibles comme telles.
- Les observations locales restent distinctes de l’historique SMAP régional.
- Les valeurs absentes restent `null` ou produisent une abstention; elles ne sont jamais inventées.

## Erreurs

Les erreurs HTTP présentent un objet `error` avec `code`, `message_fr` et `details`.
Les entrées invalides sont classées `invalid_request` ou `invalid_scientific_input`.
Les erreurs d’indisponibilité scientifique peuvent utiliser `scientific_service_unavailable`.
Dans les réponses métier, `INSUFFICIENT_DATA` ou `ABSTAINED` signale une abstention au lieu d’une recommandation opérationnelle.

## Limites

L’historique SMAP opérationnel qualifié est indisponible à 0/512 jours.
Une heure fiable d’émission Open-Meteo est indisponible.
La validation agricole sur le terrain n’est pas acquise.
Les quantiles TimesFM ne constituent pas une couverture probabiliste garantie.
Les humidifications rapides restent insuffisamment anticipées.
Les biais d’observations peuvent affecter les prévisions.
