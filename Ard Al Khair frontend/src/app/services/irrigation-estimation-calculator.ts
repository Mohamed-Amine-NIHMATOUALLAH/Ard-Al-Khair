import type { DemoAnalysis } from './irrigation-demo.service';
import { LOCAL_IRRIGATION_SCENARIO } from './irrigation-agronomy-reference';

export interface IrrigationEstimateInput {
  parcelId: string;
  parcelName: string;
  crop: string;
  areaHa?: number | null;
  kc?: number | null;
  irrigationEfficiency?: number | null;
  growthStage?: string | null;
  adjustmentPercent?: number;
}

export function irrigationProfileFor(crop: string) {
  return LOCAL_IRRIGATION_SCENARIO.crops[normalizeCrop(crop) as keyof typeof LOCAL_IRRIGATION_SCENARIO.crops]
    ?? {kc: LOCAL_IRRIGATION_SCENARIO.defaultKc, stage: 'Référence générale'};
}

export function estimateIrrigationScenario(input: IrrigationEstimateInput, at = new Date()): DemoAnalysis {
  const scenario = LOCAL_IRRIGATION_SCENARIO;
  const adjustmentPercent = input.adjustmentPercent ?? 0;
  if (!Number.isFinite(adjustmentPercent) || adjustmentPercent < -30 || adjustmentPercent > 30) {
    throw new Error('Le réglage du scénario doit rester entre −30 % et +30 %.');
  }

  const profile = irrigationProfileFor(input.crop);
  const parcelKc = validPositive(input.kc) ? input.kc : null;
  const baseKc = parcelKc ?? profile.kc;
  const kc = Math.max(0, baseKc * (1 + adjustmentPercent / 100));
  const area = validPositive(input.areaHa) ? input.areaHa : scenario.areaHa;
  const efficiency = validFraction(input.irrigationEfficiency)
    ? input.irrigationEfficiency
    : scenario.irrigationEfficiency;
  const stage = parcelKc != null ? input.growthStage?.trim() || profile.stage : profile.stage;

  let totalNetRaw = 0;
  const forecast = Array.from({length: scenario.forecastDays}, (_, index) => {
    const date = new Date(at.getFullYear(), at.getMonth(), at.getDate() + index);
    const et0 = scenario.weather.et0MmPerDay[index % scenario.weather.et0MmPerDay.length];
    const precipitation = scenario.weather.effectiveRainMmPerDay[index % scenario.weather.effectiveRainMmPerDay.length];
    const etc = et0 * kc;
    const netNeed = Math.max(etc - precipitation, 0);
    totalNetRaw += netNeed;
    return {
      date: localDate(date),
      et0: round(et0, 2),
      kc: round(kc, 2),
      etc: round(etc, 2),
      precipitation: round(precipitation, 2),
      netNeed: round(netNeed, 2),
      volume: round(netNeed * area * 10 / efficiency, 2),
    };
  });

  const totalNetNeed = round(totalNetRaw, 2);
  const totalVolume = round(totalNetNeed * area * 10 / efficiency, 2);
  const totalPrecipitation = round(forecast.reduce((sum, day) => sum + day.precipitation, 0), 2);
  const avgEt0 = round(forecast.reduce((sum, day) => sum + day.et0, 0) / forecast.length, 2);
  const avgEtc = round(forecast.reduce((sum, day) => sum + day.etc, 0) / forecast.length, 2);
  const recommendation = totalNetNeed > 0
    ? `Besoin net estimé de ${totalNetNeed.toFixed(1)} mm (${totalVolume.toFixed(1)} m³ bruts) sur ${forecast.length} jours. Vérifier les conditions de la parcelle avant intervention.`
    : 'Aucun besoin net estimé dans ce scénario. Vérifier les conditions de la parcelle avant décision.';

  return {
    parcelId: input.parcelId,
    parcelName: input.parcelName,
    crop: input.crop,
    area,
    period: `${forecast.length} jours`,
    mode: 'ESTIMATED',
    confidence: 'ESTIMATION',
    methodology: 'ETc = ET₀ × Kc ; besoin net = max(ETc − pluie efficace, 0) ; volume brut = besoin net × surface × 10 / efficience.',
    summary: 'Estimation locale sur paramètres de scénario, à confirmer sur la parcelle.',
    recommendation,
    avgEt0,
    avgKc: round(kc, 2),
    avgEtc,
    totalPrecipitation,
    totalNetNeed,
    totalVolume,
    forecast,
    assumptions: [
      `Kc de scénario : ${round(kc, 2)} (${stage}); valeur de parcelle utilisée si disponible, sinon profil cultural configuré.`,
      'ET₀ et pluie efficace proviennent de la série météo de scénario configurée, pas d’observations.',
      `Surface utilisée : ${area} ha; efficience de scénario : ${Math.round(efficiency * 100)} %.`,
      scenario.provenance,
    ],
    recommendations: [
      recommendation,
      'Confirmer la surface, le stade cultural, les paramètres du sol et les conditions météo avant toute irrigation.',
    ],
    adjustmentPercent,
    calculatedAt: at.toISOString(),
  };
}

function normalizeCrop(crop: string) {
  return crop.trim().toLocaleLowerCase('fr').normalize('NFD').replace(/\p{Diacritic}/gu, '');
}

function validPositive(value: number | null | undefined): value is number {
  return value != null && Number.isFinite(value) && value > 0;
}

function validFraction(value: number | null | undefined): value is number {
  return value != null && Number.isFinite(value) && value > 0 && value <= 1;
}

function localDate(date: Date) {
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
}

function round(value: number, digits: number) {
  const factor = 10 ** digits;
  return Math.round((value + Number.EPSILON) * factor) / factor;
}
