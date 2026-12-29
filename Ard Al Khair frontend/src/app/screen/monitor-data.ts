import { Screen, chart, facts, img, link, metrics, table, wide } from './model';

const readingRows = [['15 nov. 2026 – 10:24','18 %','24,6 °C','56 %','0,0 mm'],['15 nov. 2026 – 09:24','19 %','24,4 °C','55 %','0,0 mm'],['15 nov. 2026 – 08:24','20 %','23,9 °C','54 %','0,0 mm']];
const readings = wide(table('Mesures récentes',['Date et heure','Humidité du sol','Température','Humidité de l’air','Précipitations'],readingRows,[link('Voir l’historique','irrigations')]));
const sources = facts('Sources de données (Parcelle P-02)',[['Météo agricole','Active'],['Humidité du sol','Active'],['Suivi parcellaire','Active']],[link('Voir les sources','sources')]);
const scope = ['Exploitation','Parcelle','Culture','Période'];
const indicators = metrics([['Humidité du sol','18 %'],['Température','24,6 °C'],['Humidité de l’air','56 %'],['Précipitations','0,0 mm']]);
const evolution = chart('Évolution des mesures (Parcelle P-02)',[20,18,19,23,20,18],['Humidité du sol','Température','Humidité de l’air','Précipitations']);

export const monitorScreens: Record<string, Screen> = {
  'supervision': {fields:scope,buttons:['Actualiser'],panels:[indicators,evolution,sources,readings]},
  'simulation': {fields:scope.slice(0,3),buttons:['Lancer la simulation'],panels:[indicators,evolution,facts('Source des données',[['Source active','Données simulées (historique)'],['Dernière synchronisation','15 nov. 2026 – 10:24']],[link('Supervision des mesures','supervision')]),readings]},
  'capteurs': {fields:scope.slice(0,3),panels:[metrics([['Humidité du sol','18 %'],['Température','24,6 °C'],['Humidité de l’air','56 %'],['Conductivité (EC)','1,2 dS/m']]),evolution,facts('Capteur sélectionné',[['Identifiant','CAP-002'],['Parcelle','P-02'],['Culture','Olivier'],['Type','Humidité du sol'],['Batterie','87 %'],['Signal','Bon']],[link('Supervision des mesures','supervision'),link('Simulation','simulation')]),img('Emplacement du capteur','carte-capteur'),{...readings,wide:false}]},
  'mesures': {fields:[...scope,'Source','Variable'],buttons:['Appliquer'],panels:[chart('Évolution des mesures (P-02)',[18,19,20,18,22,18,17,20],['Humidité du sol (%)','Température (°C)']),facts('Qualité des données',[['Période analysée','01 oct. – 15 nov. 2026'],['Nombre d’observations','1 104'],['Couverture temporelle','100 %'],['Valeurs manquantes','0 (0 %)'],['Anomalies détectées','2 (0,18 %)'],['Sources utilisées','ERA5-Land, SMAP']]),table('Données historiques',['Date et heure','Source','Humidité du sol','Température','Unité'],[
    ['15 nov. 2026 – 10:00','SMAP','18 %','24,6 °C','%, °C'],
    ['15 nov. 2026 – 09:00','ERA5-Land','19 %','24,4 °C','%, °C'],
    ['15 nov. 2026 – 08:00','ERA5-Land','20 %','23,9 °C','%, °C'],
    ['15 nov. 2026 – 07:00','SMAP','20 %','23,8 °C','%, °C'],
    ['15 nov. 2026 – 06:00','ERA5-Land','19 %','23,6 °C','%, °C']
  ]),facts('Export des données',[['Période sélectionnée','01 oct. – 15 nov. 2026']])]},
  'sources': {buttons:['Ajouter une source','Synchroniser'],panels:[wide(metrics([['ERA5-Land','Disponible'],['SMAP','Disponible'],['Capteurs virtuels','Disponible']])),wide(facts('État des sources',[['ERA5-Land','Données météorologiques ECMWF'],['SMAP','Humidité du sol NASA'],['Capteurs virtuels','Données simulées locales']])),wide(table('Catalogue des données',['Source','Type de données','Résolution spatiale','Résolution temporelle','Période','Utilisation','Statut'],[['ERA5-Land','Météorologique','≈ 9 km','Horaire','2000–2026','Irrigation · Météo','Disponible'],['SMAP','Humidité du sol','≈ 9 km','2 jours','2015–2026','Irrigation','Disponible'],['Simulée','Environnementale','Variable','Minute','2026','Toutes les pages','Disponible']]))]}
};

