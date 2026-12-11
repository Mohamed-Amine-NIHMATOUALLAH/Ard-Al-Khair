import json
from dataclasses import asdict
from datetime import date, timedelta, timezone
from hashlib import sha256
from math import isclose, isfinite

from .qualification import _aware, assess_parameters, rootzone_state, stress_day
from .water_balance import VERSION, daily_balance


def _number(value, name, lower=0, upper=None, positive=False):
    if (isinstance(value, bool) or not isinstance(value, (int, float)) or not isfinite(value)
            or value < lower or (positive and value == 0) or (upper is not None and value > upper)):
        raise ValueError(f"Invalid {name}")
    return value


def recommend(snapshot, *, mode="legacy"):
    """Project an unstressed FAO-56 daily root-zone balance from an opening observation.

    Weather dates start at the opening date. Effective rain is a net infiltrated depth.
    Actual irrigation since the opening observation is supplied as net depth by date.
    """
    if mode == "qualified":
        return _qualified_decision(snapshot)
    if mode != "legacy":
        raise ValueError("Unknown irrigation decision mode")
    return _recommend(snapshot)


def _recommend(snapshot, diagnostics=None):
    required = ("as_of_date", "moisture_source", "rootzone_moisture_m3_m3",
                "field_capacity_m3_m3", "wilting_point_m3_m3", "root_depth_m",
                "depletion_fraction", "kc", "irrigation_efficiency", "weather")
    missing = [key for key in required if snapshot.get(key) is None]
    if snapshot.get("moisture_source") not in (None, "field_rootzone"):
        missing.append("field_rootzone_moisture")
    for name in ("area_m2", "flow_liters_per_minute"):
        if snapshot.get(name) is None:
            missing.append(name)
        else:
            _number(snapshot[name], name, positive=True)
    result = dict(water_stress_status="unknown", irrigation_recommended=None, recommended_date=None,
                  recommended_water_mm=None, recommended_volume_liters=None, estimated_duration_minutes=None,
                  explanation=[], explanation_fr=[], confidence_or_uncertainty="entrées de terrain et météo non calibrées",
                  missing_inputs=missing, model_version=VERSION)
    if set(missing) - {"area_m2", "flow_liters_per_minute"}:
        result["explanation"].append(
            "Une mesure racinaire locale et les paramètres agronomiques sont nécessaires pour calculer une dose."
        )
        result["explanation_fr"].append(
            "Une mesure locale de l’humidité racinaire et les paramètres agronomiques sont nécessaires pour calculer une dose."
        )
        return result
    start = date.fromisoformat(snapshot["as_of_date"])
    decision_day = date.fromisoformat(snapshot.get("decision_date", start.isoformat()))
    if decision_day < start:
        raise ValueError("Decision date cannot precede the opening observation")
    theta = _number(snapshot["rootzone_moisture_m3_m3"], "rootzone_moisture", upper=1)
    fc = _number(snapshot["field_capacity_m3_m3"], "field_capacity", upper=1, positive=True)
    wp = _number(snapshot["wilting_point_m3_m3"], "wilting_point", upper=1)
    if fc <= wp:
        raise ValueError("Field capacity must exceed wilting point")
    root = _number(snapshot["root_depth_m"], "root_depth_m", positive=True)
    p = _number(snapshot["depletion_fraction"], "depletion_fraction", upper=1, positive=True)
    kc = _number(snapshot["kc"], "kc")
    efficiency = _number(snapshot["irrigation_efficiency"], "irrigation_efficiency", upper=1, positive=True)
    taw, depletion = rootzone_state(fc, wp, root, theta)
    raw = p * taw
    result["water_stress_status"] = "at_risk" if depletion >= raw else "below_threshold"
    result["explanation"].append(f"Opening depletion {depletion:.2f} mm, RAW {raw:.2f} mm.")
    result["explanation_fr"].append(
        f"Déficit initial de {depletion:.2f} mm; réserve facilement utilisable (RFU) de {raw:.2f} mm."
    )
    if diagnostics is not None:
        diagnostics.update(reserve_useful_mm=taw, readily_available_mm=raw,
                           opening_deficit_mm=depletion)
    weather = snapshot["weather"]
    if not weather:
        missing.append("daily_weather")
        return result
    validated = []
    actual = {}
    history = snapshot.get("irrigation_history", ())
    if history is None:
        missing.append("irrigation_history")
        return result
    for record in history:
        when = date.fromisoformat(record["date"])
        if when >= start:
            actual[when] = actual.get(when, 0) + _number(record["net_mm"], "irrigation net_mm")
    simulated_history = snapshot.get("simulated_irrigation_history", ())
    if not isinstance(simulated_history, (list, tuple)):
        raise ValueError("simulated_irrigation_history must be a list")
    simulated = {}
    for record in simulated_history:
        if not isinstance(record, dict):
            raise ValueError("Simulated irrigation records must be objects")
        when = date.fromisoformat(record["date"])
        if when >= start:
            simulated[when] = simulated.get(when, 0) + _number(
                record["net_mm"], "simulated irrigation net_mm"
            )
    for index, row in enumerate(weather):
        day = start + timedelta(days=index)
        if date.fromisoformat(row["date"]) != day:
            raise ValueError("Weather must start at as_of_date and be consecutive")
        rain = row.get("effective_rain_mm")
        total = row.get("precipitation_mm")
        runoff = row.get("runoff_mm")
        if total is not None:
            total = _number(total, "precipitation_mm")
        if runoff is not None:
            runoff = _number(runoff, "runoff_mm")
        if rain is not None:
            rain = _number(rain, "effective_rain_mm")
        if total is not None and runoff is not None:
            if runoff > total:
                raise ValueError("Runoff cannot exceed total precipitation")
            infiltrated = total - runoff
            if rain is not None and not isclose(rain, infiltrated, abs_tol=1e-9, rel_tol=0):
                raise ValueError("Effective and total-minus-runoff precipitation disagree")
            rain = infiltrated
        elif total is not None and rain is not None and rain > total:
            raise ValueError("Effective precipitation cannot exceed total precipitation")
        capillary = row.get("capillary_rise_mm", 0.0)
        absent = [name for name, value in (("et0_mm", row.get("et0_mm")),
                  ("effective_rain_mm", rain), ("capillary_rise_mm", capillary)) if value is None]
        if absent:
            missing.extend(absent)
            return result
        validated.append((day, kc * _number(row["et0_mm"], "et0_mm"), rain,
                          _number(capillary, "capillary_rise_mm"), total, runoff, row))
    decision_covered = validated[-1][0] >= decision_day
    for day, etc, rain, capillary, total, runoff, row in validated:
        actual_net = actual.get(day, 0)
        simulated_net = simulated.get(day, 0)
        balance = daily_balance(taw, depletion, rain, actual_net + simulated_net, capillary, etc)
        depletion = balance["final_deficit"]
        if diagnostics is not None:
            diagnostics["by_date"][day.isoformat()] = _balance_record(
                day,
                balance,
                total,
                runoff,
                row,
                actual_net,
                simulated_net,
                day in actual,
                day in simulated,
            )
        if day >= decision_day and (depletion >= raw or isclose(depletion, raw, rel_tol=1e-14, abs_tol=0)) and result["irrigation_recommended"] is None:
            area, flow = snapshot.get("area_m2"), snapshot.get("flow_liters_per_minute")
            gross, volume, duration = _application(depletion, efficiency, area, flow)
            result.update(irrigation_recommended=True, recommended_date=day.isoformat(),
                          recommended_water_mm=gross, recommended_volume_liters=volume,
                          estimated_duration_minutes=duration)
            result["explanation"].append(
                f"Déficit projeté en fin de journée de {depletion:.2f} mm; "
                f"ETc de {etc:.2f} mm; pluie efficace de {rain:.2f} mm."
            )
            result["explanation_fr"].append(
                f"Déficit projeté en fin de journée de {depletion:.2f} mm; ETc de {etc:.2f} mm; pluie efficace de {rain:.2f} mm."
            )
            if diagnostics is None:
                return result
    if not decision_covered:
        missing.append("weather_from_decision_date")
    elif result["irrigation_recommended"] is None:
        result["irrigation_recommended"] = False
        result["explanation"].append(
            "Le déficit projeté reste inférieur à la réserve facilement utilisable sur l’horizon météo fourni."
        )
        result["explanation_fr"].append(
            "Le déficit projeté reste inférieur à la réserve facilement utilisable sur l’horizon météo fourni."
        )
    return result


def _balance_record(
    day,
    balance,
    total,
    runoff,
    row,
    actual_net_irrigation,
    simulated_net_irrigation,
    actual_irrigation_recorded,
    simulated_irrigation_recorded,
):
    timestamp = day.isoformat()
    if actual_irrigation_recorded and simulated_irrigation_recorded:
        irrigation_source = "irrigation_history_and_scenario"
    elif actual_irrigation_recorded:
        irrigation_source = "irrigation_history"
    elif simulated_irrigation_recorded:
        irrigation_source = "simulated_scenario"
    else:
        irrigation_source = "no_application_assumed"
    sources = {
        "precipitation": (total, "weather_input", "estimated"),
        "runoff": (runoff, "weather_input", "estimated"),
        "infiltrated_rain": (balance["infiltrated_rain"],
                             "precipitation_minus_runoff" if total is not None and runoff is not None
                             else "effective_rain_input", "estimated"),
        "standard_et": (balance["standard_et"], "crop_coefficient_times_weather_et0", "estimated"),
        "net_irrigation": (
            balance["net_irrigation"],
            irrigation_source,
            "simulated" if simulated_irrigation_recorded
            else "declared" if actual_irrigation_recorded else "assumed",
        ),
        "actual_net_irrigation": (
            actual_net_irrigation,
            "irrigation_history",
            "declared" if actual_irrigation_recorded else "assumed",
        ),
        "simulated_net_irrigation": (
            simulated_net_irrigation,
            "simulated_scenario",
            "simulated" if simulated_irrigation_recorded else "assumed",
        ),
        "capillary_rise": (balance["capillary_rise"], "capillary_rise_input"
                           if "capillary_rise_mm" in row else "no_capillary_supply_assumed",
                           "estimated" if "capillary_rise_mm" in row else "assumed"),
    }
    fields = {name: (value, "daily_water_balance", "calculated") for name, value in balance.items()}
    fields.update(sources)
    return {
        "version": VERSION,
        "assumptions": [
            "La capacité de la zone racinaire est fixe; les apports infiltrés sont disponibles avant le bilan journalier de l’ET.",
            "Le surplus restant est drainé en profondeur en fin de journée.",
            "L’ET réelle est limitée par le stock; le stress de la culture n’est pas paramétré.",
            "La remontée capillaire et les irrigations non documentées sont supposées nulles.",
        ],
        "fields": {name: {"value": value, "unit": "mm", "source": source,
                          "valid_day": timestamp, "status": status if value is not None else "unavailable"}
                   for name, (value, source, status) in fields.items()},
    }


def recalculate(snapshot, *, mode="legacy", **changes):
    """Replace updated inputs and recompute. Pass the complete weather or history list when it changes."""
    return recommend({**snapshot, **changes}, mode=mode)


DECISION_VERSION = "ard-irrigation-v3134"


def _application(net, efficiency, area, flow):
    gross = net / efficiency
    liters = gross * area if area is not None else None
    return gross, liters, liters / flow if liters is not None and flow is not None else None


def _qualified_decision(request):
    issued = request.get("issued_at")
    if _aware(issued):
        issued = issued.astimezone(timezone.utc)
    else:
        issued = None
    horizon = request.get("horizon_hours")
    scenarios = request.get("scenarios") or {}
    result = dict(
        decision_status=None, scientific_mode="agronomic_fao56_single_kc",
        issued_at_utc=issued.isoformat() if issued else None, valid_until_utc=None,
        available_horizons=[], input_qualification={}, soil_water_balance=None,
        stress_analysis=None, forecast_water_balance={}, irrigation_recommendation=None,
        uncertainty_analysis={"method": "scénarios bornés non probabilistes", "status": "données insuffisantes"},
        abstention_reasons=[], explanation_fr=[], source_traceability={
            "parameters": {}, "ml_context_used": False, "units": {"water_balance": "mm", "ks": "1"}},
        engine_version=DECISION_VERSION, requires_human_confirmation=True,
        recalculation_conditions=["Nouvelle mesure racinaire", "Nouvelle prévision ou pluie observée",
                                  "Irrigation nette confirmée", "Paramètre ou contrainte révisé"],
    )

    def finish(status, message, reasons=()):
        result.update(decision_status=status, abstention_reasons=list(reasons))
        result["explanation_fr"].append(message)
        canonical = json.dumps(result, sort_keys=True, ensure_ascii=False, default=lambda x: x.isoformat(),
                               allow_nan=False)
        encoded = json.loads(canonical)
        encoded["decision_id"] = sha256(canonical.encode("utf-8")).hexdigest()
        return encoded

    max_age = request.get("max_age")
    if (issued is None or horizon not in (24, 48, 72) or len(scenarios) < 2
            or not isinstance(max_age, timedelta) or max_age <= timedelta(0)):
        return finish("INSUFFICIENT_DATA", "Émission, fraîcheur, horizon valide et deux scénarios documentés requis.",
                      ["request_metadata_or_scenarios_missing"])
    missing, unreliable = [], []
    counts, deadlines, outcomes, states = [], [], {}, {}
    for name, scenario in sorted(scenarios.items()):
        parameters = scenario.get("parameters") or {}
        result["source_traceability"]["parameters"][name] = {
            key: {field: value for field, value in asdict(item).items() if field not in ("value", "uncertainty")}
            for key, item in sorted(parameters.items())
        }
        weather = scenario.get("weather") or []
        received = scenario.get("forecast_received_at")
        valid_until = scenario.get("forecast_valid_until")
        qualification = assess_parameters(
            parameters, crop=request.get("crop"), stage=request.get("stage"),
            known_crops=request.get("known_crops", ()), parcel_id=request.get("parcel_id"),
            at=issued, max_age=max_age, forecast_valid_until=valid_until,
            forecast_received_at=received, first_flux_at=weather[0].get("starts_at") if weather else issued,
            scenario_margins=(),
        )
        # Cross-scenario margins are checked from these actual trajectories below.
        qualification["missing"].remove("scenario_bounds")
        local = parameters.get("theta")
        if local is not None and _aware(local.timestamp) and local.timestamp != issued:
            qualification["unreliable"].append("opening_state_not_at_issue")
        if not scenario.get("basis"):
            qualification["missing"].append("scenario_basis")
        qualified_days = []
        for index, row in enumerate(weather[:horizon//24]):
            start = issued + timedelta(days=index)
            end = start + timedelta(days=1)
            if row.get("starts_at") != start or row.get("ends_at") != end:
                qualification["missing"].append("continuous_daily_coverage")
                break
            if not _aware(valid_until) or valid_until < end:
                qualification["missing"].append("forecast_validity_covers_step")
                break
            fields = ("et0_mm", "infiltrated_rain_mm", "confirmed_net_irrigation_mm", "capillary_rise_mm")
            if any(row.get(key) is None for key in fields) or not row.get("source") or not row.get("flux_basis"):
                qualification["missing"].append("daily_flux_or_provenance")
                break
            if not _aware(received) or not received + max_age > issued:
                qualification["unreliable"].append("forecast_expired_at_issue")
                break
            try:
                for key in fields:
                    _number(row[key], key)
            except ValueError:
                qualification["invalid"].append("daily_flux")
                break
            if row["infiltrated_rain_mm"] > 0 and row.get("rain_before_et") is not True:
                qualification["unreliable"].append("rain_timing_unqualified")
                break
            if row["confirmed_net_irrigation_mm"] > 0 and (
                    row.get("irrigation_confirmed") is not True or row.get("irrigation_applied_at") != start
                    or start > issued):
                qualification["unreliable"].append("irrigation_unconfirmed")
                break
            qualified_days.append(row)
        counts.append(len(qualified_days))
        qualification["abstain"] = bool(qualification["missing"] or qualification["invalid"] or qualification["unreliable"])
        result["input_qualification"][name] = qualification
        missing.extend(f"{name}:{key}" for key in qualification["missing"])
        unreliable.extend(f"{name}:{key}" for key in qualification["invalid"] + qualification["unreliable"])
        if qualification["abstain"]:
            continue
        deadlines.append(min(valid_until, received + max_age))
        values = {key: item.value for key, item in parameters.items()}
        taw, opening = rootzone_state(values["fc"], values["wp"], values["zr"], values["theta"])
        states[name] = (values, taw, opening, qualified_days)
        trajectory = _project(issued, values, taw, opening, qualified_days, received)
        result["forecast_water_balance"][name] = trajectory
        raw = taw * values["p"]
        first = _first_need(opening, raw, trajectory)
        if first is None:
            dry = _project(issued, values, taw, opening, qualified_days, received, omit_rain=True)
            dry_need = _first_need(opening, raw, dry)
            postpone = request.get("pending_intervention") is True and dry_need is not None
            outcomes[name] = ("POSTPONE_IRRIGATION" if postpone else "NO_IRRIGATION", None)
        else:
            outcomes[name] = ("IRRIGATE_NOW" if first == 0 else "SCHEDULE_IRRIGATION", first)
    count = min(counts, default=0)
    result["available_horizons"] = list(range(24, 24*count+1, 24))
    if deadlines:
        result["valid_until_utc"] = min(deadlines).astimezone(timezone.utc).isoformat()
    if missing:
        return finish("INSUFFICIENT_DATA", "Des entrées indispensables ou des pas météo sont absents.", missing + unreliable)
    if unreliable:
        result["uncertainty_analysis"]["status"] = "qualification insuffisante"
        return finish("LOW_CONFIDENCE", "La qualité, la cohérence ou la chronologie des entrées est insuffisante.", unreliable)
    if count*24 != horizon:
        return finish("INSUFFICIENT_DATA", "L’horizon demandé dépasse la couverture météo qualifiée.",
                      ["requested_horizon_incomplete"])
    result["soil_water_balance"] = {name: {"opening_deficit_mm": opening, "taw_mm": taw,
        "raw_mm": values["p"]*taw} for name, (values,taw,opening,_) in states.items()}
    result["stress_analysis"] = {name: {"min_ks": min(row["ks"] for row in rows),
        "first_threshold_hours": outcomes[name][1]} for name,rows in result["forecast_water_balance"].items()}
    result["uncertainty_analysis"]["scenarios"] = {
        name: {"status": status, "first_threshold_hours": hour, "basis": scenarios[name]["basis"]}
        for name,(status,hour) in outcomes.items()
    }
    for name, rows in result["forecast_water_balance"].items():
        initial = result["soil_water_balance"][name]
        result["explanation_fr"].append(
            f"{name} : déficit initial {initial['opening_deficit_mm']:.2f} mm, RAW {initial['raw_mm']:.2f} mm, "
            f"Kc {states[name][0]['kc']:.3g}, déficit final {rows[-1]['final_deficit']:.2f} mm, "
            f"pluie infiltrée {sum(row['infiltrated_rain'] for row in rows):.2f} mm, "
            f"Ks minimal {result['stress_analysis'][name]['min_ks']:.3f}.")
    if len(set(outcomes.values())) != 1:
        result["uncertainty_analysis"]["status"] = "contradictoire"
        return finish("LOW_CONFIDENCE", "Les scénarios divergent sur le besoin, le report ou son échéance.",
                      ["scenario_decisions_disagree"])
    status, hour = next(iter(outcomes.values()))
    result["uncertainty_analysis"]["status"] = "robuste sur les scénarios fournis"
    if hour is None:
        message = ("Les hypothèses de pluie qualifiées maintiennent le déficit sous RAW à chaque pas. "
                   "Sans cette pluie, une intervention serait nécessaire. Soumettre le report à confirmation."
                   if status == "POSTPONE_IRRIGATION" else
                   "Le déficit reste sous RAW à tous les pas demandés, selon les scénarios fournis.")
        return finish(status, message)
    recommendation, reasons = _proposal(request, issued, hour, states, scenarios)
    result["irrigation_recommendation"] = recommendation
    if reasons:
        result["uncertainty_analysis"]["status"] = "sensible aux contraintes d’application"
    return finish(status, f"Seuil préventif atteint à {hour} h. Le pas journalier ne fixe pas une heure d’application."
                  + (" Dose suspendue : " + ", ".join(reasons) + "." if reasons else
                     " Dose simulée vers une réserve cible explicite, à confirmer."))


def _at_threshold(deficit, raw):
    return deficit >= raw or isclose(deficit, raw, rel_tol=1e-14)


def _first_need(opening, raw, trajectory):
    if _at_threshold(opening, raw):
        return 0
    return next((step["horizon_hours"] for step in trajectory if step["raw_reached"]), None)


def _project(issued, values, taw, opening, weather, received, omit_rain=False, intervention=None):
    steps = []
    for index, row in enumerate(weather):
        planned = intervention[1] if intervention is not None and index == intervention[0] else 0
        rain = row["infiltrated_rain_mm"] if not omit_rain else 0
        step = stress_day(taw, opening, values["p"], rain, row["confirmed_net_irrigation_mm"] + planned,
                          row["capillary_rise_mm"], values["kc"]*row["et0_mm"])
        step.update(horizon_hours=24*(index+1), starts_at=row["starts_at"], ends_at=row["ends_at"],
                    raw_reached=_at_threshold(step["final_deficit"], step["raw"]),
                    source=row["source"], flux_basis=row["flux_basis"], forecast_received_at=received,
                    forecast_age_hours=(issued-received).total_seconds()/3600,
                    confirmed_irrigation_mm=row["confirmed_net_irrigation_mm"],
                    proposed_irrigation_mm=planned)
        steps.append(step)
        opening = step["final_deficit"]
    return steps


def _proposal(request, issued, hour, states, scenarios):
    result = dict(net_mm=None, gross_mm=None, volume_m3=None, duration_h=None,
                  intervention_step_start_utc=(issued+timedelta(hours=max(0,hour-24))).isoformat(),
                  threshold_hours=hour, simulated_trajectories={}, dose_withheld_reasons=[])
    target, cap = request.get("target_deficit_fraction"), request.get("max_net_application_mm")
    area, area_status = _qualified_geometry(request, "area_m2", "m2")
    flow, flow_status = _qualified_geometry(request, "flow_liters_per_minute", "L/min")
    result["application_geometry"] = {"area_m2": area_status, "flow_liters_per_minute": flow_status}
    try:
        _number(target, "target_deficit_fraction", upper=1)
        _number(cap, "max_net_application_mm", positive=True)
    except ValueError:
        result["dose_withheld_reasons"].append("application_policy_or_optional_geometry_invalid")
        return result, result["dose_withheld_reasons"]
    result["target_deficit_fraction"] = target
    result["max_net_application_mm"] = cap
    index = max(0, hour//24-1)
    needs, limits = {}, {}
    for name, (values,taw,opening,weather) in states.items():
        received = scenarios[name]["forecast_received_at"]
        step = _project(issued, values, taw, opening, weather[:index+1], received)[-1]
        if target >= values["p"]:
            result["dose_withheld_reasons"].append("target_must_be_below_raw")
            return result, result["dose_withheld_reasons"]
        storage = step["pre_et_deficit"]
        low, high = 0.0, min(cap,storage)
        row = weather[index]
        def final(net):
            return stress_day(taw, step["opening_deficit"], values["p"], row["infiltrated_rain_mm"],
                     row["confirmed_net_irrigation_mm"]+net, row["capillary_rise_mm"],
                     step["standard_et"])["final_deficit"]
        if final(high) > target*taw + 1e-9:
            result["dose_withheld_reasons"].append(f"{name}:target_unreachable_with_application_limits")
            return result, result["dose_withheld_reasons"]
        if final(0) > target*taw:
            for _ in range(48):
                middle = (low+high)/2
                if final(middle) > target*taw:
                    low = middle
                else:
                    high = middle
            needs[name] = high
        else:
            needs[name] = 0.0
        limits[name] = min(cap, storage)
    efficiencies = {name: values["efficiency"] for name, (values, _, _, _) in states.items()}
    gross = max(need/efficiencies[name] for name, need in needs.items())
    if gross <= 0 or any(gross * efficiency > limits[name] + 1e-9
                         for name, efficiency in efficiencies.items()):
        result["dose_withheld_reasons"].append("no_common_positive_dose_within_storage_limits")
        return result, result["dose_withheld_reasons"]
    applied = {name: gross * efficiency for name, efficiency in efficiencies.items()}
    representative = min(applied.values())
    _, liters, minutes = _application(representative, min(efficiencies.values()), area, flow)
    result.update(net_mm=representative, gross_mm=gross,
                  net_scenario_range_mm=[min(applied.values()), max(applied.values())],
                  net_required_by_scenario_mm=needs, efficiency_by_scenario=efficiencies,
                  volume_m3=liters/1000 if liters is not None else None,
                  duration_h=minutes/60 if minutes is not None else None,
                  area_m2=area, flow_liters_per_minute=flow)
    for name,(values,taw,opening,weather) in states.items():
        result["simulated_trajectories"][name] = _project(
            issued, values, taw, opening, weather, scenarios[name]["forecast_received_at"],
            intervention=(index,applied[name]))
    return result, []


def _qualified_geometry(request, field, unit):
    value = request.get(field)
    if value is None:
        return None, {"status": "missing", "unit": unit}
    record = (request.get("geometry_evidence") or {}).get(field) or {}
    try:
        _number(value, field, positive=True)
    except ValueError:
        return None, {"status": "invalid", "unit": unit}
    observed = record.get("timestamp")
    if (record.get("unit") != unit or record.get("qualification") != "reviewed"
            or not record.get("source") or not record.get("version")
            or not _aware(observed) or observed > request["issued_at"]):
        return None, {"status": "unqualified", "unit": unit}
    return value, {"status": "reviewed", "unit": unit, "source": record["source"],
                   "version": record["version"], "timestamp": observed}
