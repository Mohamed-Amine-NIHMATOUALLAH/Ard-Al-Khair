export const textures = {
  UNKNOWN:'Non déterminé', SAND:'Sableux', SILT:'Limoneux', CLAY:'Argileux',
  LOAM:'Franc', SANDY_LOAM:'Franc sableux', CLAY_LOAM:'Franc argileux', SILTY_CLAY_LOAM:'Limon-argileux'
} as const;
export const origins = {USER:'Déclaration utilisateur', LAB:'Analyse de laboratoire', ESTIMATE:'Estimation'} as const;
export const drainages = {UNKNOWN:'Non déterminé', POOR:'Faible', MODERATE:'Modéré', GOOD:'Bon'} as const;
export const measures = [
  {key:'sand',label:'Sable (%)',max:100}, {key:'silt',label:'Limon (%)',max:100}, {key:'clay',label:'Argile (%)',max:100},
  {key:'ph',label:'pH',max:14}, {key:'depth',label:'Profondeur exploitable (cm)',max:null},
  {key:'organic',label:'Matière organique (%)',max:100}, {key:'ec',label:'Conductivité électrique (dS/m)',max:null},
  {key:'capacity',label:'Capacité au champ (% vol.)',max:100}, {key:'wilting',label:'Point de flétrissement (% vol.)',max:100},
  {key:'density',label:'Densité apparente (g/cm³)',max:null}
] as const;
export type Soil = Record<typeof measures[number]['key'],number|null> & {texture:keyof typeof textures; drainage:keyof typeof drainages; origin:keyof typeof origins; date:string|null; method:string|null};
export function emptySoil():Soil {
  return {texture:'UNKNOWN',drainage:'UNKNOWN',origin:'USER',date:null,method:null,sand:null,silt:null,clay:null,ph:null,depth:null,organic:null,ec:null,capacity:null,wilting:null,density:null};
}
export function soilError(s:Soil):string {
  for(const f of measures){
    const v=s[f.key];
    if(v!==null && (!Number.isFinite(v)||v<0||(f.max!==null&&v>f.max)||(['density','depth'].includes(f.key)&&v===0)))return 'Valeur hors limites';
  }
  const fractions=[s.sand,s.silt,s.clay].filter((x):x is number=>x!==null);
  const sum=fractions.reduce((a,b)=>a+b,0);
  if(sum>100.01 || (fractions.length===3 && Math.abs(sum-100)>0.01))return 'Vérifiez les fractions de texture (total de 100 %).';
  if(s.capacity!==null && s.wilting!==null && s.wilting>s.capacity)return 'Le point de flétrissement dépasse la capacité au champ.';
  return '';
}
export function currentSoil(plot?:{soilHistory?:Soil[]}):Soil {return plot?.soilHistory?.at(-1)??emptySoil();}
export function soilHistory(plot:{soilHistory?:Soil[]}, draft:Soil):Soil[] {
  const history=plot.soilHistory??[];
  if(JSON.stringify(currentSoil(plot))===JSON.stringify(draft))return history;
  return [...history,{...draft}];
}
