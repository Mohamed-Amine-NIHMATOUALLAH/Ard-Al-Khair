"""Daily water accounting within a fixed effective root zone."""
from math import isfinite, ulp

VERSION = "ard-fao56-v3132"


def depth(value, name):
    if isinstance(value, bool) or not isinstance(value, (int, float)) or not isfinite(value) or value < 0:
        raise ValueError(f"Invalid {name}")
    return value


def daily_balance(taw, opening, infiltrated_rain, net_irrigation, capillary_rise, standard_et):
    """All quantities are in mm per step. Drain same-day surplus after ET."""
    for name, value in locals().copy().items():
        depth(value, name)
    if taw == 0 or opening > taw:
        raise ValueError("Invalid root-zone capacity or opening deficit")
    initial = taw - opening
    inputs = infiltrated_rain + net_irrigation + capillary_rise
    available = depth(initial + inputs, "available stock")
    actual_et = min(standard_et, available)
    after_et = available - actual_et
    drainage = max(0, after_et - taw)
    final = min(taw, after_et)
    residual = available - (actual_et + drainage + final)
    tolerance = 16 * ulp(max(1.0, available))
    if abs(residual) > tolerance:
        raise ArithmeticError("Daily water balance does not close")
    return {
        "taw": taw, "opening_deficit": opening, "initial_stock": initial,
        "infiltrated_rain": infiltrated_rain, "net_irrigation": net_irrigation,
        "capillary_rise": capillary_rise, "total_infiltrated_inputs": inputs,
        "standard_et": standard_et, "actual_et": actual_et,
        "unmet_et": standard_et - actual_et, "deep_percolation": drainage,
        "final_stock": final, "final_deficit": taw - final,
        "residual": residual, "tolerance": tolerance,
    }
