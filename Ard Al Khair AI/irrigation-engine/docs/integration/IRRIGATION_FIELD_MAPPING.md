# Correspondance des champs pour Spring Boot et Angular

## Identité et contexte

| Champ | Provenance | Format |
|---|---|---|
| `metadata.mode` | Backend ou requête | `simulation`, `historical`, `operational` |
| `parcel_context.parcel_id` | Spring Boot | chaîne |
| `parcel_context.crop_id` | Spring Boot | chaîne |
| `soil_moisture_history[].observation_date` | Collecteur historique/régional | ISO 8601 UTC |
| `soil_moisture_history[].measurement_scope` | Collecteur | `regional` ou `parcel` |
| `soil_moisture_history[].unit` | Collecteur | `m3/m3` |

## Humidité et seuil

| Champ | Signification | Unité |
|---|---|---|
| `current_conditions.rootzone_moisture_m3_m3` | Mesure locale qualifiée uniquement | `m3/m3` |
| `soil_moisture_forecast[].q10` | Quantile informatif TimesFM | `m3/m3` |
| `soil_moisture_forecast[].q50` | Médiane informative | `m3/m3` |
| `soil_moisture_forecast[].q90` | Quantile informatif | `m3/m3` |
| `irrigation_threshold.taw_mm` | Réserve utile totale | `mm` |
| `irrigation_threshold.raw_mm` | Réserve facilement utilisable | `mm` |
| `irrigation_threshold.volumetric_threshold_m3_m3` | `θFC - p × (θFC - θPWP)` | `m3/m3` |

Une valeur SMAP régionale ne doit jamais être affichée comme une mesure racinaire locale de parcelle.

## Météo et bilan

| Champ | Signification | Unité |
|---|---|---|
| `evapotranspiration_series[].et0_mm` | Évapotranspiration de référence | `mm` |
| `evapotranspiration_series[].etc_mm` | Évapotranspiration culturale | `mm` |
| `precipitation_series[].precipitation_mm` | Précipitation observée ou prévue | `mm` |
| `precipitation_series[].effective_rain_mm` | Pluie efficace explicitement qualifiée | `mm` |
| `water_needs_series[].projected_deficit_mm` | Déficit hydrique journalier projeté | `mm` |
| `water_needs_series[].net_irrigation_mm` | Apport net déjà qualifié ou scénario | `mm` |

## Recommandation

| Champ | Signification |
|---|---|
| `recommendation.decision` | Décision scientifique |
| `recommendation.priority` | Priorité |
| `recommendation.recommended_date` | Date proposée |
| `recommendation.recommended_window` | Fenêtre éventuelle |
| `recommendation.net_dose_mm` | Dose nette |
| `recommendation.gross_dose_mm` | Dose brute |
| `recommendation.water_volume_m3_per_ha` | Volume par hectare |
| `recommendation.total_water_volume_m3` | Volume total |
| `recommendation.duration_minutes` | Durée |
| `recommendation.irrigation_method` | Méthode |
| `recommendation.explanation_fr` | Justification française |
| `recommendation.human_confirmation_required` | Confirmation humaine requise |

## Scénarios

`scenario_comparison.scenarios[].recommended_*` décrit la recommandation calculée.
`scenario_comparison.scenarios[].simulated_application` décrit uniquement une hypothèse.
Pour `no_additional_irrigation`, les champs simulés doivent rester nuls.
Spring Boot ne doit jamais convertir `simulated_application` en irrigation effectuée.

## Recalcul

| Champ | Signification |
|---|---|
| `recalculation.old_plan_id` | Plan confirmé conservé |
| `recalculation.new_recommendation` | Nouvelle proposition |
| `recalculation.forecast_action.action` | `reuse`, `unavailable` ou recalcul |
| `recalculation.revision_required` | Nouvelle confirmation nécessaire |

## Qualité et abstention

Afficher `warnings`, `limitations`, `data_quality`, `reason_codes` et `explanation_fr`.
Un état `ABSTAINED` ou `INSUFFICIENT_DATA` n’autorise aucune irrigation ni aucun déclenchement automatique.
