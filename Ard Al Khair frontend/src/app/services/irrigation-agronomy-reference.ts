export interface AgronomyReferenceSource {
  document: string;
  pdfPage: number;
  printedPage: number;
  detail: string;
}

export const IRRIGATION_AGRONOMY_REFERENCE = {
  method: 'Bilan hydrique journalier inspiré de FAO-56',
  sources: [
    {
      document: 'Rapport_Ard_Al_Khair_final.pdf',
      pdfPage: 70,
      printedPage: 56,
      detail: 'Équations du bilan hydrique et description des paramètres requis.',
    },
    {
      document: 'Rapport_Ard_Al_Khair_final.pdf',
      pdfPage: 98,
      printedPage: 84,
      detail: 'Bibliographie : Allen et al., FAO Irrigation and Drainage Paper 56 (1998).',
    },
  ] satisfies AgronomyReferenceSource[],
  equations: [
    {label: 'Évapotranspiration culturale', expression: 'ETc = Kc × ET₀'},
    {label: 'Réserve totale disponible', expression: 'TAW = 1 000 × (capacité au champ − point de flétrissement) × profondeur racinaire'},
    {label: 'Réserve facilement utilisable', expression: 'RAW = p × TAW'},
    {label: 'Déficit journalier', expression: 'Dr,t = Dr,t−1 − pluie efficace − irrigation + ETa + percolation profonde'},
    {label: 'Dose brute', expression: 'Dose brute = dose nette / efficience d’application'},
  ],
  inputs: [
    {key: 'kc', label: 'Kc associé à la culture et au stade'},
    {key: 'fieldCapacity', label: 'Capacité au champ'},
    {key: 'wiltingPoint', label: 'Point de flétrissement permanent'},
    {key: 'rootDepthM', label: 'Profondeur racinaire'},
    {key: 'depletionFraction', label: 'Fraction p de déplétion'},
    {key: 'initialDeficit', label: 'Déficit hydrique racinaire initial'},
    {key: 'et0', label: 'ET₀ issue de données météorologiques'},
    {key: 'effectivePrecipitation', label: 'Pluie efficace'},
    {key: 'irrigationEfficiency', label: 'Efficience d’application'},
    {key: 'area', label: 'Surface de la parcelle'},
  ],
} as const;

export const LOCAL_IRRIGATION_SCENARIO = {
  weather: {
    et0MmPerDay: [4.1, 4.3, 4.5, 4.6, 4.4, 4.2, 4.3],
    effectiveRainMmPerDay: [0, 0, 0.4, 0, 0.2, 0, 0],
  },
  areaHa: 1,
  irrigationEfficiency: 0.85,
  flowRateM3H: 10,
  forecastDays: 7,
  defaultKc: 0.9,
  crops: {
    tomates: {kc: 1.15, stage: 'Mi-saison'},
    tomate: {kc: 1.15, stage: 'Mi-saison'},
    ble: {kc: 1.15, stage: 'Mi-saison'},
    'ble tendre': {kc: 1.15, stage: 'Mi-saison'},
    'ble dur': {kc: 1.15, stage: 'Mi-saison'},
    oliviers: {kc: 0.65, stage: 'Verger établi'},
    olivier: {kc: 0.65, stage: 'Verger établi'},
  },
  provenance: 'Paramètres locaux configurés pour une estimation; à remplacer par les données qualifiées de la parcelle.',
} as const;

export type AgronomyInputKey = typeof IRRIGATION_AGRONOMY_REFERENCE.inputs[number]['key'];

export function unavailableAgronomyInputs(
  available: Partial<Record<AgronomyInputKey, number | null>>,
): string[] {
  return IRRIGATION_AGRONOMY_REFERENCE.inputs
    .filter(input => available[input.key] == null)
    .map(input => input.label);
}
