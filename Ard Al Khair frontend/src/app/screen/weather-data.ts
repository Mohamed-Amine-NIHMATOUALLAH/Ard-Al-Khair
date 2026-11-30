import { Screen, chart, facts, img, link, metrics, table, wide } from './model';

const fields = ['Exploitation','Parcelle','Culture','Période'];
const outlook = {title:'Prévisions sur 7 jours',kind:'forecast' as const,wide:true};
const conditions = facts('Conditions actuelles',[['Ferme Al Atlas · P-02','24,6 °C'],['Conditions','Partiellement nuageux'],['Humidité de l’air','48 %'],['Vent','12 km/h'],['Pression','1016 hPa']]);
const weatherChart = chart('Évolution des conditions (7 prochains jours)',[24,27,26,23,24,22,24],['Température maximale','Température minimale'],'meteo');
const warning = facts('Alertes et risques (7 prochains jours)',[['Risque de pluie faible','18 et 19 novembre (≈ 2 mm au total)']],[link('Voir les alertes climatiques','alertes')]);
const detail = facts('Détail des prévisions',[['Date','Jeu. 20 nov. 2026'],['Température','25 °C / 14 °C'],['Précipitations','0 mm'],['Vent','11 km/h'],['Humidité de l’air','46 %']]);
export const weatherScreens: Record<string, Screen> = {
  'meteo': {fields,buttons:['Actualiser'],panels:[conditions,facts('Indicateurs pour l’irrigation',[['Humidité du sol (SMAP)','19,2 %'],['ET₀ estimée','4,8 mm/j'],['Pluie prévue (7 jours)','2 mm']],[link('Recommandation d’irrigation','irrigation')]),detail,outlook,warning,facts('Impact agricole (P-02 — Tomate)',[['Stress hydrique','Modéré'],['Besoin en irrigation','Élevé'],['Risque de stress thermique','Faible'],['Risque de maladies','Faible']],[link('Voir l’évolution météo','evolution-meteo')])]},
  'evolution-meteo': {fields:['Exploitation','Parcelle','Culture','Source'],tabs:['Température','Précipitations'],buttons:['Actualiser'],panels:[conditions,weatherChart,outlook,detail,warning,facts('Historique',[['Source','ERA5-Land']],[link('Consulter l’historique','historique-meteo')])]},
  'historique-meteo': {fields:['Exploitation','Parcelle','Variable','Période','Source'],buttons:['Appliquer'],panels:[chart('Évolution de la température (P-02)',[29,32,30,29,27,27,26],['Température maximale','Température minimale'],'meteo'),facts('Résumé de la période',[['Température moyenne','20,4 °C'],['Température maximale','32,1 °C'],['Température minimale','12,3 °C'],['Précipitations cumulées','18,4 mm'],['Humidité relative moyenne','54 %']]),table('Données historiques (extrait)',['Date','Temp. moy.','Temp. max.','Temp. min.','Précipitations','Vent','Humidité'],[['15 nov. 2026','24,8','29,5','15,0','0,0','11,4','53'],['14 nov. 2026','24,0','28,7','14,6','0,0','10,2','54'],['13 nov. 2026','23,1','28,1','13,9','0,0','11,9','55'],['12 nov. 2026','21,5','26,7','13,3','1,7','9,9','58']]),facts('Sélection rapide',[['Variables','Température · Précipitations · Vent · Humidité']],[link('Voir les prévisions','meteo')])]},
  'alertes': {fields:['Exploitation','Parcelle','Type d’alerte','Période'],buttons:['Actualiser'],panels:[facts('Niveau de risque actuel',[['Ferme Al Atlas','Modéré'],['Risque principal','Pluie forte']]),table('Alertes climatiques (5)',['Type','Parcelle','Période','Gravité','Statut'],[['Forte pluie','P-02','18–19 nov.','Modérée','En cours'],['Chaleur intense','P-01','17–20 nov.','Élevée','À venir'],['Vent violent','P-03','21 nov.','Modérée','À venir'],['Gel','P-04','22 nov.','Modérée','À venir'],['Sécheresse','Toutes','Novembre','Modérée','En cours']]),facts('Détail de l’alerte',[['Type','Fortes pluies'],['Gravité','Modérée'],['Parcelle','P-02'],['Prévision','2 à 8 mm'],['Recommandation','Surveiller l’état des sols']],[link('Consulter les prévisions','meteo')]),img('Zones concernées','carte-alertes')]}
};

const diagnoses = [
  ['15 nov. 2026 – 10:24','P-02','Tomate','Mildiou de la tomate','96,7 %'],
  ['12 nov. 2026 – 16:08','P-01','Pomme de terre','Alternariose','93,1 %'],
  ['10 nov. 2026 – 09:37','P-03','Poivron','Saine','98,4 %'],
  ['08 nov. 2026 – 14:26','P-02','Tomate','Oïdium','92,6 %'],
  ['04 nov. 2026 – 11:18','P-04','Olivier','Tache foliaire','88,9 %'],
  ['02 nov. 2026 – 17:30','P-01','Tomate','Résultat incertain','68,2 %']
];
const diagnosisDetail = facts('Résultat du diagnostic',[['Maladie prédite','Mildiou de la tomate'],['Nom scientifique','Phytophthora infestans'],['Confiance','96,7 %'],['Culture analysée','Tomate'],['Recommandations','Retirer les feuilles fortement infectées et surveiller la parcelle']],[],'tomate-detail');
export const otherScreens: Record<string, Screen> = {
  'diagnostic': {fields:fields.slice(0,3),panels:[{title:'Importer l’image',kind:'upload',asset:'tomate'},diagnosisDetail,wide(table('Historique des diagnostics',['Date','Parcelle','Culture','Résultat','Confiance'],diagnoses.slice(0,3),[link('Voir tout l’historique','diagnostics')]))]},
  'diagnostics': {fields:[...fields.slice(0,3),'Résultat','Période'],buttons:['Appliquer'],panels:[table('Historique des diagnostics',['Date','Parcelle','Culture','Résultat','Confiance'],diagnoses),{...diagnosisDetail,title:'Détail du diagnostic'}]},
  'tableau-de-bord': {banner:'banniere-accueil',panels:[metrics([['Exploitations','5'],['Parcelles','24'],['Cultures','8'],['Surface totale','342,5 ha']]),{title:'État général des parcelles',kind:'distribution',variant:'dashboard'},chart('Évolution de l’humidité du sol',[35,28,26,31,32,28,27]),{...conditions,title:'Météo — Région de Meknès',links:[link('Météo et prévisions','meteo')]},facts('Résultats des modèles IA',[['Diagnostic des maladies','Maladie détectée · Tache foliaire'],['Irrigation intelligente','Besoin estimé : 28 mm'],['Prévisions et risques','Risque modéré']],[link('Diagnostic','diagnostic'),link('Recommandation d’irrigation','irrigation'),link('Alertes climatiques','alertes')]),facts('Suivi des interventions',[['Diagnostic de maladie effectué','Parcelle P-02'],['Irrigation recommandée','Parcelle P-02'],['Données de capteurs mises à jour','Parcelle P-02']],[link('Voir les interventions','interventions')])]}
};

