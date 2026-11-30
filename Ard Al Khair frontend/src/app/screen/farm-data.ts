import { Screen, chart, facts, img, link, metrics, table, wide } from './model';

const plots = [
  ['P-01', '15,5 ha', 'Blé tendre', 'Saine'],
  ['P-02', '20,0 ha', 'Olivier', 'Saine'],
  ['P-03', '12,5 ha', 'Oranger', 'À surveiller'],
  ['P-04', '10,0 ha', 'Vigne', 'Saine'],
  ['P-05', '14,0 ha', 'Maïs', 'À risque']
];
const details = [['Code','P-02'],['Superficie','20,0 ha'],['Exploitation','Ferme Al Atlas'],['Localisation','Région de Meknès'],['Date de création','12 mars 2024'],['Statut','Saine']];
const orchard = [['Culture actuelle','Olivier'],['Variété','Picholine'],['Date de plantation','15 mars 2024'],['Âge de la culture','2 ans'],['État de la culture','Saine']];
const workRows = [
  ['13 nov. 2026','Irrigation','P-02','Olivier','Irrigation de maintien','Réalisée'],
  ['12 nov. 2026','Traitement','P-04','Vigne','Traitement préventif','Réalisée'],
  ['10 nov. 2026','Fertilisation','P-01','Blé tendre','Apport d’engrais azoté','Réalisée'],
  ['01 nov. 2026','Travaux culturaux','P-01','Blé tendre','Désherbage mécanique','Réalisée'],
  ['28 oct. 2026','Irrigation','P-02','Olivier','Irrigation après fertilisation','Réalisée']
];
export const farmScreens: Record<string, Screen> = {
  'parcelles': {
    fields: ['Exploitation','Culture','État'], tabs: ['Carte','Liste'],
    panels: [img('','carte-parcelles'),facts('Parcelle sélectionnée',[['Parcelle','P-02'],['État','Saine'],...details.slice(1,3),...orchard.slice(0,2),['Type de sol','Limon-argileux'],['Irrigation','Goutte-à-goutte']],[link('Voir les détails','parcelle'),link('Voir l’état de la parcelle','parcelle-saine')]),table('Liste des parcelles',['Code','Superficie','Culture','État'],plots,[link('Ouvrir P-02','parcelle')])]
  },
  'parcelle-saine': {
    tabs: ['Vue d’ensemble','Données & Capteurs','Diagnostic maladies','Irrigation','Historique des interventions'], buttons: ['Modifier','Archiver'],
    panels: [img('Localisation de la parcelle','carte-saine'),facts('Informations de la parcelle',[details[0],details[1],orchard[0],orchard[2],orchard[1],['Type de sol','Limon-argileux'],details[5]],[],'olives-saines'),metrics([['Humidité du sol','24,8 %'],['Température','26,4 °C'],['Humidité de l’air','58,0 %'],['NDVI (végétation)','0,76']]),chart('Évolution de l’humidité du sol',[24,20,27,29,24,25,30,24]),facts('Recommandations IA',[['Irrigation','Aucune irrigation requise'],['Suivi','Poursuivre la surveillance']],[link('Voir les mesures','capteurs')])]
  },
  'parcelle': {
    tabs: ['Vue d’ensemble','Culture & Productions','Sol & Caractéristiques','Historique des interventions'],buttons: ['Modifier','Archiver'],
    panels: [img('Localisation de la parcelle','carte-p02'),facts('Informations générales', details,[link('État de la parcelle','parcelle-saine')]),facts('Culture actuelle',orchard,[],'olives'),facts('Sol & Caractéristiques',[['Type de sol','Limon-argileux'],['pH (estimation)','7,4'],['Matière organique','2,1 %'],['Drainage','Bon'],['Pente moyenne','2,5 %'],['Système d’irrigation','Goutte-à-goutte']])]
  },
  'cultures': {
    fields: ['Exploitation','Parcelle','Culture','État'],buttons: ['Ajouter une culture'],
    panels: [metrics([['Cultures actives','3'],['Blé tendre','1 parcelle'],['Olivier','1 parcelle'],['Vigne','1 parcelle']]),wide(table('Liste des cultures',['Culture','Exploitation','Parcelle','Superficie','Date plantation','Stade de culture','État'],[['Blé tendre','Ferme Al Atlas','P-01','15,5 ha','10 oct. 2024','Croissance','Saine'],['Olivier','Ferme Al Atlas','P-02','30,0 ha','15 mars 2024','Production','Saine'],['Vigne','Ferme Al Atlas','P-04','10,0 ha','01 avr. 2024','Développement','À surveiller']],[link('Voir la parcelle','parcelle')])),{title:'Calendrier cultural',kind:'calendar',variant:'cultures'},facts('Prochaines actions',[['Traitement préventif','Vigne (P-04)'],['Irrigation','Olivier (P-02)'],['Fertilisation','Blé tendre (P-01)']],[link('Voir les interventions','interventions')])]
  },
  'ferme': {
    tabs: ['Vue d’ensemble','Parcelles (5)','Informations générales'],buttons: ['Modifier','Supprimer'],
    panels: [img('Localisation de l’exploitation','carte-ferme',[link('Ouvrir la carte','parcelles')]),table('Parcelles de l’exploitation (5)',['Code','Superficie','Culture actuelle','État'],plots,[link('Voir toutes les parcelles','parcelles'),link('Voir P-02','parcelle')]),facts('Informations générales',[['Superficie totale','120,0 ha'],['Nombre de parcelles','5'],['Culture active','4'],['Type d’exploitation','Polyculture'],['Système d’irrigation','Goutte-à-goutte']]),{title:'Répartition des cultures',kind:'distribution'},facts('Interventions récentes',workRows.slice(0,3).map(row => [row[1],row[4]]),[link('Voir tout','interventions')]),facts('Analyses IA — Synthèse',[['Diagnostic maladies','Aucune anomalie détectée'],['Irrigation intelligente','Irrigation recommandée']],[link('Consulter','irrigation')])]
  },
  'exploitations': {
    banner: 'banniere-exploitations', fields: ['Exploitation','Région','Culture','Trier par'],tabs: ['Carte','Liste'],buttons: ['Ajouter une exploitation'],
    panels: [{title:'Mes exploitations (5)',kind:'farms',wide:true,rows:[['Ferme Al Atlas','Région Meknès','120,0 ha','8','3','carte-atlas'],['Exploitation Oued Zem','Région Khouribga','75,5 ha','5','2','carte-oued'],['Domaine Al Ghazala','Région Berkane','60,0 ha','4','2','carte-ghazala'],['Ferme Al Amal','Région Agadir','50,0 ha','4','2','carte-amal'],['Domaine Tafilalet','Région Fès','37,0 ha','3','1','carte-tafilalet']]}]
  },
  'interventions': {
    fields: ['Exploitation','Parcelle','Culture','Période'],tabs:['Toutes','Irrigation','Traitement','Fertilisation','Travaux culturaux'],buttons:['Nouvelle intervention'],
    panels:[table('Liste des interventions',['Date','Intervention','Parcelle','Culture','Description','Statut'],workRows),facts('Détail de l’intervention',[['Intervention','Irrigation'],['Statut','Réalisée'],['Date','13 nov. 2026'],['Parcelle','P-02'],['Culture','Olivier'],['Description','Irrigation de maintien'],['Quantité','30 mm'],['Durée','3 h'],['Enregistrée par','Mohamed Amine']],[link('Voir la parcelle','parcelle')]),facts('Chronologie des interventions (Parcelle P-02)',workRows.map(row=>[row[0],row[1]]))]
  }
};


