export const navigation = [
    {title:'Tableau de bord', icon:'home', route:'tableau-de-bord', children:[]},
    {title:'Exploitations & Parcelles', icon:'farm', route:'exploitations', children:['parcelles','cultures','interventions']},
    {title:'Diagnostic des maladies', icon:'leaf', route:'diagnostic', children:['diagnostics']},
    {title:'Irrigation intelligente', icon:'water', route:'irrigation', children:['planification','irrigations']},
    {title:'Autres analyses', icon:'ai', route:'simulation', children:['recalcul','previsions-irrigation']},
  ];
