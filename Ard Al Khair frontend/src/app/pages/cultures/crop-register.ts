import { Injectable, signal } from '@angular/core';

export interface Species {id:string; name:string; icon:string}
export interface CropAssignment {
  id:string; farmId:string; plotCode:string; speciesId:string;
  planted:string; stage:string; state:string; variety:string|null; campaignId:string|null;
}
export const species:Species[]=[
  {id:'wheat',name:'Blé tendre',icon:'wheat'},{id:'olive',name:'Olivier',icon:'olive'},
  {id:'grapes',name:'Vigne',icon:'grapes'},{id:'orange',name:'Oranger',icon:'orange'},{id:'corn',name:'Maïs',icon:'corn'}
];
export interface SeasonBand {label:string;start:number;end:number;color:string}
export const calendarBands:Record<string,SeasonBand[]>={
 wheat:[{label:'Croissance',start:1.5,end:25,color:'green'},{label:'Épiaison',start:35,end:64,color:'pale'},{label:'Maturation',start:72,end:98.5,color:'gold'}],
 olive:[{label:'Floraison',start:9.5,end:40,color:'lilac'},{label:'Grossissement',start:49,end:76,color:'light'},{label:'Récolte',start:79,end:98.5,color:'deep'}],
 grapes:[{label:'Débourrement',start:3.3,end:30,color:'pale'},{label:'Croissance',start:32,end:62,color:'grass'},{label:'Vendange',start:72,end:94.5,color:'purple'}]
};
export const plannedActions=[
 {id:'nov-preventive',assignmentId:'atlas-vine',label:'Traitement préventif',date:'2026-11-12'},
 {id:'nov-water',assignmentId:'atlas-olive',label:'Irrigation',date:'2026-11-15'},
 {id:'nov-nutrition',assignmentId:'atlas-wheat',label:'Fertilisation',date:'2026-11-18'}
];
@Injectable({providedIn:'root'})
export class CropRegister {
 readonly query=signal('');
 readonly rows=signal<CropAssignment[]>([
  {id:'atlas-wheat',farmId:'atlas',plotCode:'P-01',speciesId:'wheat',planted:'2024-10-10',stage:'Croissance',state:'Saine',variety:null,campaignId:null},
  {id:'atlas-olive',farmId:'atlas',plotCode:'P-02',speciesId:'olive',planted:'2024-03-15',stage:'Production',state:'Saine',variety:'Picholine',campaignId:null},
  {id:'atlas-vine',farmId:'atlas',plotCode:'P-04',speciesId:'grapes',planted:'2024-04-01',stage:'Développement',state:'À surveiller',variety:null,campaignId:null},
  {id:'oued-wheat-1',farmId:'oued',plotCode:'P-06',speciesId:'wheat',planted:'2024-10-10',stage:'Croissance',state:'Saine',variety:null,campaignId:null},
  {id:'oued-wheat-2',farmId:'oued',plotCode:'P-07',speciesId:'wheat',planted:'2024-10-10',stage:'Croissance',state:'Saine',variety:null,campaignId:null},
  {id:'oued-wheat-3',farmId:'oued',plotCode:'P-08',speciesId:'wheat',planted:'2024-10-10',stage:'Croissance',state:'Saine',variety:null,campaignId:null},
  {id:'oued-wheat-4',farmId:'oued',plotCode:'P-09',speciesId:'wheat',planted:'2024-10-10',stage:'Croissance',state:'Saine',variety:null,campaignId:null},
  {id:'oued-corn',farmId:'oued',plotCode:'P-10',speciesId:'corn',planted:'2024-04-15',stage:'Production',state:'Saine',variety:null,campaignId:null},
  {id:'ghazala-orange-1',farmId:'ghazala',plotCode:'P-11',speciesId:'orange',planted:'2024-03-15',stage:'Production',state:'Saine',variety:null,campaignId:null},
  {id:'ghazala-orange-2',farmId:'ghazala',plotCode:'P-12',speciesId:'orange',planted:'2024-03-15',stage:'Production',state:'Saine',variety:null,campaignId:null},
  {id:'ghazala-orange-3',farmId:'ghazala',plotCode:'P-13',speciesId:'orange',planted:'2024-03-15',stage:'Production',state:'Saine',variety:null,campaignId:null},
  {id:'ghazala-olive',farmId:'ghazala',plotCode:'P-14',speciesId:'olive',planted:'2024-03-15',stage:'Production',state:'Saine',variety:null,campaignId:null},
  {id:'amal-corn-1',farmId:'amal',plotCode:'P-15',speciesId:'corn',planted:'2024-04-15',stage:'Croissance',state:'Saine',variety:null,campaignId:null},
  {id:'amal-corn-2',farmId:'amal',plotCode:'P-16',speciesId:'corn',planted:'2024-04-15',stage:'Croissance',state:'Saine',variety:null,campaignId:null},
  {id:'amal-vine-1',farmId:'amal',plotCode:'P-17',speciesId:'grapes',planted:'2024-04-01',stage:'Développement',state:'Saine',variety:null,campaignId:null},
  {id:'amal-vine-2',farmId:'amal',plotCode:'P-18',speciesId:'grapes',planted:'2024-04-01',stage:'Développement',state:'Saine',variety:null,campaignId:null},
  {id:'tafilalet-vine-1',farmId:'tafilalet',plotCode:'P-19',speciesId:'grapes',planted:'2024-04-01',stage:'Développement',state:'Saine',variety:null,campaignId:null},
  {id:'tafilalet-vine-2',farmId:'tafilalet',plotCode:'P-20',speciesId:'grapes',planted:'2024-04-01',stage:'Développement',state:'Saine',variety:null,campaignId:null},
  {id:'tafilalet-vine-3',farmId:'tafilalet',plotCode:'P-21',speciesId:'grapes',planted:'2024-04-01',stage:'Développement',state:'Saine',variety:null,campaignId:null}
 ]);
 save(row:CropAssignment){this.rows.update(rows=>rows.some(r=>r.id===row.id)?rows.map(r=>r.id===row.id?row:r):[...rows,row]);}
 remove(id:string){this.rows.update(rows=>rows.filter(r=>r.id!==id));}
}
