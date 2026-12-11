"""Deterministic agronomic scenario comparisons based on the existing FAO-56 engine."""
from __future__ import annotations

from copy import deepcopy
from datetime import date
from math import isfinite
from typing import Mapping

from .recommendation_engine import recommendation_from_snapshot


def compare_scenarios(snapshot: Mapping, alternatives: Mapping[str, Mapping], *,
                      mode: str = "simulation", data_quality: Mapping | None = None) -> dict:
    """Compare explicit alternatives; no yield or water-saving claim is inferred."""
    if not alternatives:
        raise ValueError("At least one named scenario is required")
    names = {"no_additional_irrigation", "proposed_irrigation", "postponed_irrigation", "alternative_dose"}
    unknown = set(alternatives) - names
    if unknown:
        raise ValueError(f"Unsupported scenario names: {', '.join(sorted(unknown))}")
    base_snapshot = deepcopy(dict(snapshot))
    baseline = recommendation_from_snapshot(base_snapshot, mode=mode, data_quality=data_quality)
    results = {}
    for name, option in alternatives.items():
        candidate = deepcopy(base_snapshot)
        simulated_application = {
            "status": "NONE",
            "date": None,
            "net_dose_mm": 0.0,
            "gross_dose_mm": 0.0,
            "water_volume_m3": 0.0,
            "physical_actuation_authorized": False,
        }
        if name != "no_additional_irrigation":
            on = option.get("date")
            net_mm = option.get("net_dose_mm")
            if not isinstance(on, str) or net_mm is None:
                results[name] = {
                    "status": "INSUFFICIENT_DATA",
                    "reason_codes": ["scenario_date_or_net_dose_missing"],
                    "explanation_fr": ["La date ou la dose nette du scénario est indisponible."],
                    "assumptions": [],
                }
                continue
            scenario_date = date.fromisoformat(on)
            weather = candidate.get("weather") or []
            if (
                not weather
                or scenario_date < date.fromisoformat(candidate["as_of_date"])
                or scenario_date > date.fromisoformat(weather[-1]["date"])
            ):
                results[name] = {
                    "status": "INSUFFICIENT_DATA",
                    "reason_codes": ["scenario_date_outside_weather_horizon"],
                    "explanation_fr": ["La date du scénario est hors de l’horizon météo fourni."],
                    "assumptions": [],
                }
                continue
            if (
                isinstance(net_mm, bool)
                or not isinstance(net_mm, (int, float))
                or not isfinite(net_mm)
                or net_mm < 0
            ):
                raise ValueError("Scenario net_dose_mm must be a non-negative number")
            simulated_application.update(
                status="HYPOTHETICAL_NOT_ACTUATED",
                date=on,
                net_dose_mm=float(net_mm),
            )
            candidate["simulated_irrigation_history"] = [{"date": on, "net_mm": float(net_mm)}]
        else:
            candidate["simulated_irrigation_history"] = []
        outcome = recommendation_from_snapshot(candidate, mode=mode, data_quality=data_quality)
        calculation = outcome.get("calculation") or {}
        rows = calculation.get("water_needs") or []
        efficiency = candidate.get("irrigation_efficiency")
        area = candidate.get("area_m2")
        if simulated_application["net_dose_mm"] > 0:
            if (
                isinstance(efficiency, (int, float))
                and not isinstance(efficiency, bool)
                and isfinite(efficiency)
                and 0 < efficiency <= 1
            ):
                simulated_application["gross_dose_mm"] = (
                    simulated_application["net_dose_mm"] / efficiency
                )
                if isinstance(area, (int, float)) and not isinstance(area, bool) and isfinite(area) and area > 0:
                    simulated_application["water_volume_m3"] = (
                        simulated_application["gross_dose_mm"] * area / 1000
                    )
                else:
                    simulated_application["water_volume_m3"] = None
            else:
                simulated_application["gross_dose_mm"] = None
                simulated_application["water_volume_m3"] = None
        results[name] = {
            "status": outcome["decision"],
            "irrigation_date": outcome["recommended_date"],
            "net_dose_mm": outcome["net_dose_mm"],
            "gross_dose_mm": outcome["gross_dose_mm"],
            "total_water_volume_m3": outcome["total_water_volume_m3"],
            "recommended_net_dose_mm": outcome["net_dose_mm"],
            "recommended_gross_dose_mm": outcome["gross_dose_mm"],
            "recommended_water_volume_m3": outcome["total_water_volume_m3"],
            "simulated_application": simulated_application,
            "maximum_projected_deficit_mm": max(
                (row["projected_deficit_mm"] for row in rows
                 if isinstance(row.get("projected_deficit_mm"), (int, float))),
                default=None,
            ),
            "raw_mm": calculation.get("readily_available_mm"),
            "reason_codes": outcome["reason_codes"],
            "explanation_fr": [
                "Aucun apport supplémentaire n’est appliqué; la dose affichée est une recommandation distincte."
                if name == "no_additional_irrigation"
                else "L’apport est hypothétique et sert uniquement à simuler le bilan hydrique."
            ],
            "assumptions": outcome["assumptions"],
            "limitations": [
                "Le scénario est une simulation et ne représente pas un apport réellement effectué.",
                "Aucun rendement agricole ni pourcentage d’économie d’eau n’est calculé.",
            ],
        }
    return {
        "baseline": baseline,
        "scenarios": results,
        "comparison_basis": "comparaison de scénarios indépendants avec le bilan FAO-56",
        "probabilistic": False,
        "water_savings_pct": None,
        "yield_effect": None,
    }
