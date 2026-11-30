import { Screen, chart, facts, link, metrics, table, wide } from './model';

const scope = ['Exploitation','Parcelle','Culture','Période'];
const schedule = link('Planifier cette irrigation','planification');
const history = link('Voir l’historique des irrigations','irrigations');
const advice = facts('Recommandation d’irrigation',[['Irrigation recommandée','Dans les prochaines 24 à 48 heures'],['Besoin estimé','28 mm'],['Durée estimée','≈ 3 h 30'],['Méthode','Goutte-à-goutte']],[schedule,history]);
const needs = chart('Évolution de l’humidité du sol',[34,31,27,22,17,15,16,19],['Humidité du sol (SMAP)','Seuil d’irrigation (20 %)'],'irrigation');
const conditions = metrics([['Humidité du sol','19,2 %'],['Température','24,6 °C'],['Humidité de l’air','48 %'],['Précipitations','0 mm'],['ET₀','4,8 mm/j']]);
const recalculation = facts('Recalcul intelligent',[['Recalcul automatique','Actif'],['Fréquence de recalcul','Toutes les 24 heures'],['Source','ERA5-Land · SMAP']],[link('Prévisions des besoins','previsions-irrigation')]);
const rows = [
  ['15 nov. 2026','P-02','Tomate','Goutte-à-goutte','28','28','0 %','Réalisée'],
  ['12 nov. 2026','P-03','Tomate','Goutte-à-goutte','24','20','-17 %','Réalisée'],
  ['9 nov. 2026','P-04','Olivier','Goutte-à-goutte','26','26','0 %','Réalisée'],
  ['6 nov. 2026','P-01','Pomme de terre','Goutte-à-goutte','24','25','+4 %','Réalisée'],
  ['3 nov. 2026','P-02','Tomate','Goutte-à-goutte','30','30','0 %','Réalisée'],
  ['31 oct. 2026','P-01','Tomate','Goutte-à-goutte','30','25','-17 %','Réalisée'],
  ['28 oct. 2026','P-04','Olivier','Localisée','18','18','0 %','Réalisée']
];
export const irrigationScreens: Record<string, Screen> = {
  'irrigation': {fields:scope,tabs:['Évolution de l’humidité du sol','Évapotranspiration (ET₀)','Précipitations'],buttons:['Calculer la recommandation'],panels:[needs,advice,conditions,facts('Actions',[['Statut','Données simulées']],[schedule,history,link('Voir le recalcul','recalcul')])]},
  'recalcul': {fields:scope,tabs:['Évolution de l’humidité du sol','Évapotranspiration (ET₀)','Précipitations','Prévision des besoins'],buttons:['Recalculer maintenant','Calculer la recommandation'],panels:[needs,advice,conditions,recalculation,facts('Informations sur la météo',[['Source','ERA5-Land'],['Mise à jour','15 novembre 2026']],[link('Consulter la météo','meteo')])]},
  'previsions-irrigation': {fields:scope,tabs:['Évolution de l’humidité du sol','Besoins en eau (mm)','Prévisions météo'],buttons:['Recalculer maintenant'],panels:[needs,advice,conditions,recalculation,{title:'Prévision des besoins (prochains jours)',kind:'forecast'}]},
  'planification': {fields:['Exploitation','Parcelle','Culture','Période'],tabs:['Mois','Semaine','Liste'],buttons:['Synchroniser la météo','Planifier une irrigation'],panels:[{title:'Novembre 2026',kind:'calendar'},facts('Proposition de l’IA',[['Date recommandée','20 nov. 2026'],['Nouvelle date proposée','16 nov. 2026'],['Motif','Humidité prévue du sol insuffisante']],[link('Voir la recommandation','irrigation')]),table('Irrigations programmées',['Date','Parcelle','Culture','Quantité','Méthode','Statut'],[['16 nov. 2026','P-02','Tomate','28 mm','Goutte-à-goutte','Validée'],['19 nov. 2026','P-04','Tomate','20 mm','Goutte-à-goutte','Planifiée'],['24 nov. 2026','P-02','Tomate','30 mm','Goutte-à-goutte','Planifiée']],[history]),{title:'Planifier une irrigation',kind:'forms'}]},
  'irrigations': {fields:['Exploitation','Parcelle','Culture','Méthode','Période'],buttons:['Appliquer'],panels:[table('Historique des irrigations',['Date','Parcelle','Culture','Méthode','Recommandée (mm)','Réalisée (mm)','Écart','Statut'],rows),facts('Détail de l’irrigation',[['Date','15 nov. 2026'],['Parcelle','P-02'],['Culture','Tomate'],['Méthode','Goutte-à-goutte'],['Durée','3 h 30']],[schedule],'tomates'),facts('Comparaison IA vs Réalité',[['Quantité recommandée','28 mm'],['Quantité réalisée','28 mm'],['Écart','0 %']])]}
};

