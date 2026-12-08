export const navigation = [
    {title:'Tableau de bord', icon:'home', route:'tableau-de-bord', children:[]},
    {title:'Exploitations & Parcelles', icon:'farm', route:'exploitations', children:['exploitations','parcelles','cultures','interventions']},
    {title:'Capteurs & Données', icon:'sensor', route:'capteurs', children:['capteurs','supervision','mesures','sources']},
    {title:'Diagnostic des maladies', icon:'leaf', route:'diagnostic', children:['diagnostic','diagnostics']},
    {title:'Irrigation intelligente', icon:'water', route:'irrigation', children:['irrigation','planification','irrigations']},
    {title:'Météo & Prévisions', icon:'weather', route:'meteo', children:['meteo','historique-meteo','evolution-meteo','alertes']},
    {title:'Autres modèles IA', icon:'ai', route:'simulation', children:['simulation','recalcul','previsions-irrigation']},
    {title:'Analyses & Rapports', icon:'chart', route:'mesures', children:[]},
    {title:'Administration', icon:'admin', route:'sources', children:['sources','exploitations']}
  ];
