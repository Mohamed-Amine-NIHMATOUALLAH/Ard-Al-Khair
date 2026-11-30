import { farmScreens } from '../../screen/farm-data';

export interface ParcelHealthSnapshot {
  plotCode:string;
  source:'demonstration';
  indicators:{label:string;value:string;unit:string;icon:string;status:string}[];
  humidity:{day:number;value:number}[];
  recommendations:{kind:'irrigation'|'surveillance';label:string;text:string;icon:string;route:string}[];
}
const panel=farmScreens['parcelle-saine'].panels[2];
const details=[
  ['soil-water','Normale'],['temperature','Optimale'],['air-water','Normale'],['ndvi','Bonne']
];
export const healthyP02:ParcelHealthSnapshot={
  plotCode:'P-02',source:'demonstration',
  indicators:(panel.rows??[]).map(([label,quantity],i)=>{
    const [value,unit='']=quantity.replace(',','.').split(' ');
    return {label:i===1?'Température':label,value,unit,icon:details[i][0],status:details[i][1]};
  }),
  // Approximate readings digitised from the mock-up, in percentage points.
  humidity:[26,21.5,27.7,29.5,24,29.5,23.8].map((value,i)=>({day:10+i,value})),
  recommendations:[
    {kind:'irrigation',label:'Irrigation',text:'Aucune irrigation requise (humidité suffisante).',icon:'water-advice',route:'/irrigation'},
    {kind:'surveillance',label:'Suivi',text:'Poursuivre la surveillance sanitaire de la culture.',icon:'leaf-advice',route:'/diagnostic'}
  ]
};
