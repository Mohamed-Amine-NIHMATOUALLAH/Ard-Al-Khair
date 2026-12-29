"""Conservative FAO rule-based screening for locally described Moroccan parcels."""
import argparse
from datetime import date
import json
import math
from pathlib import Path


ROOT = Path(__file__).resolve().parent
VERSION = "crop-aptitude-v1"
BASE = "https://ecocrop.apps.fao.org/ecocrop/srv/en/dataSheet?id="

NUMBERS = {
    ("parcelle","latitude"): (-90,90), ("parcelle","longitude"): (-180,180),
    ("climat","temperature_moyenne_c"): (-50,60),
    ("sol","ph"): (0,14), ("sol","profondeur_exploitable_cm"): (1,500),
    ("eau","disponibilite_effective_mm"): (0,10000),
}
TEXT_FIELDS = (
    ("parcelle","id"), ("parcelle","pays"), ("climat","source"), ("sol","source"), ("eau","source"),
    ("climat","debut_saison"), ("climat","fin_saison"), ("sol","drainage"),
)


def parse(record):
    if not isinstance(record,dict):
        return {},[],["requete_invalide"]
    values,missing,invalid = {},[],[]
    for group,key in (*NUMBERS,*TEXT_FIELDS):
        nested=record.get(group)
        dotted=f"{group}.{key}"
        if nested is None or isinstance(nested,dict) and nested.get(key) is None:
            missing.append(dotted)
            continue
        if not isinstance(nested,dict):
            invalid.append(dotted)
            continue
        value=nested[key]
        bounds=NUMBERS.get((group,key))
        if bounds is None:
            valid=isinstance(value,str) and bool(value.strip())
        else:
            valid=type(value) in (int,float) and bounds[0]<=value<=bounds[1] and math.isfinite(value)
        if valid:
            values[key]=value
        else:
            invalid.append(dotted)
    if values.get("pays","MA")!="MA":
        invalid.append("parcelle.pays_hors_perimetre")
    if values.get("drainage","bien_draine") not in ("bien_draine","excessif","mal_draine"):
        invalid.append("sol.drainage")
    if {"debut_saison","fin_saison"} <= values.keys():
        try:
            start,end=(date.fromisoformat(values[key]) for key in ("debut_saison","fin_saison"))
            duration=(end-start).days+1
            if not 1<=duration<=365:
                raise ValueError("invalid season duration")
            values["cycle_jours"]=duration
        except ValueError:
            invalid.append("climat.periode_saison")
    return values,missing,invalid


def interval(value, optimal, absolute):
    if not absolute[0]<=value<=absolute[1]:
        return "hors_criteres"
    return "favorable" if optimal[0]<=value<=optimal[1] else "a_verifier"


def assess(crop, data, water_source):
    checks={
        "temperature":interval(data["temperature_moyenne_c"],crop["temp_opt"],crop["temp_abs"]),
        "ph":interval(data["ph"],crop["ph_opt"],crop["ph_abs"]),
        "duree_cycle":interval(data["cycle_jours"],crop["cycle_jours"],crop["cycle_jours"]),
        "profondeur_exploitable":interval(data["profondeur_exploitable_cm"],
                                         [crop["profondeur_preferee_cm"],500],
                                         [crop["profondeur_min_cm"],500]),
        "eau_sur_cycle": ("hors_criteres" if data["disponibilite_effective_mm"]<crop["eau_mm_cycle"][0] else
                          "a_verifier" if data["disponibilite_effective_mm"]<crop["eau_mm_cycle"][1] else "favorable"),
    }
    drainage=crop["drainage"]
    constraint=("non_documente_dans_la_fiche" if drainage is None else
                "a_verifier" if data["drainage"]=="excessif" and "excessif" in drainage else
                "compatible" if data["drainage"] in drainage else "hors_criteres")
    return {
        "id":crop["id"],"culture":crop["nom"],"nom_scientifique":crop["scientifique"],
        "criteres":checks,"drainage":constraint,
        "criteres_favorables":[k for k,v in checks.items() if v=="favorable"],
        "contraintes":[k for k,v in checks.items() if v!="favorable"]+
                       (["drainage"] if constraint!="compatible" else []),
        "nombre_criteres_favorables":sum(v=="favorable" for v in checks.values()),
        "eligible": "hors_criteres" not in checks.values() and constraint!="hors_criteres",
        "statut_agronomique":"conditionnel",
        "references":{"temperatures_opt_c":crop["temp_opt"],"temperatures_abs_c":crop["temp_abs"],
                      "ph_opt":crop["ph_opt"],"ph_abs":crop["ph_abs"],"cycle_jours":crop["cycle_jours"],
                      "profondeur_min_cm":crop["profondeur_min_cm"],"profondeur_preferee_cm":crop["profondeur_preferee_cm"],
                      "eau_mm_sur_cycle":crop["eau_mm_cycle"],"ecocrop":BASE+str(crop["ecocrop"]),"fao_eau":water_source},
    }


def run(record):
    result={"version":VERSION,"maturite":"prototype_regles_agronomiques",
            "statut":"donnees_insuffisantes","cultures_recommandees":[],"cultures_ecartees":[],
            "informations_manquantes":[],"erreurs":[],
            "limites":["Classement indicatif sur quatre cultures. Les plages génériques doivent être vérifiées au Maroc par variété et saison.",
                       "La note compte les critères favorables. Elle ne représente ni une probabilité ni une prévision de rendement.",
                       "Fertilité N-P-K, salinité, texture détaillée, gel, répartition de l’eau et débouchés restent à vérifier localement."]}
    data,missing,invalid=parse(record)
    result.update(informations_manquantes=missing,erreurs=invalid)
    if invalid:
        result["statut"]="entree_invalide"
    if missing or invalid:
        return result
    profile=json.loads((ROOT/"model/criteres.json").read_text())
    if profile["version"]!=VERSION:
        raise ValueError("Catalogue agronomique incompatible")
    scored=[assess(crop,data,profile["source_eau"]) for crop in profile["cultures"]]
    eligible=[row for row in scored if row["eligible"]]
    eligible.sort(key=lambda row:(-row["nombre_criteres_favorables"],row["id"]))
    ranks={n:i for i,n in enumerate(sorted({r["nombre_criteres_favorables"] for r in eligible},reverse=True),1)}
    for row in eligible:
        row["rang"]=ranks[row["nombre_criteres_favorables"]]
    return {**result,"statut":"classement_indicatif" if eligible else "aucun_candidat_selon_criteres",
            "parcelle": {k:data[k] for k in ("id","pays","latitude","longitude")},
            "sources_entree":{k:record[k]["source"] for k in ("climat","sol","eau")},
            "conditions_evaluees":{k:data[k] for k in ("temperature_moyenne_c","ph","profondeur_exploitable_cm",
                                 "debut_saison","fin_saison","cycle_jours","drainage","disponibilite_effective_mm")},
            "cultures_recommandees":eligible,
            "cultures_ecartees":[row for row in scored if not row["eligible"]]}


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input",type=Path,required=True)
    parser.add_argument("--output",type=Path)
    args=parser.parse_args()
    try:
        record=json.loads(args.input.read_text())
    except (OSError,json.JSONDecodeError) as error:
        parser.error(str(error))
    serialized=json.dumps(run(record),ensure_ascii=False,allow_nan=False,indent=2)+"\n"
    if args.output is None:
        print(serialized,end="")
    else:
        with args.output.open("x",encoding="utf-8") as stream:
            stream.write(serialized)


if __name__=="__main__":
    main()
