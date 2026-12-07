import { Injectable, signal } from '@angular/core';

export interface AtlasPlot { code:string; hectares:number; crop:string; state:string; icon:string; remoteId?:string; version?:number; name?:string; localisation?:string }
export const cropShares = [
  {crop:'Olivier',ha:40,color:'#26980b'}, {crop:'Blé tendre',ha:30,color:'#ffbd00'},
  {crop:'Vigne',ha:18,color:'#b856dc'}, {crop:'Oranger',ha:12.5,color:'#ff9800'},
  {crop:'Maïs',ha:14,color:'#64bfff'}, {crop:'Autres',ha:5.5,color:'#e5e5e5'}
];
export const activities = [
  {title:'Irrigation',plot:'Parcelle P-02',date:'15 nov. 2026',planned:false},
  {title:'Traitement préventif',plot:'P-03',date:'12 nov. 2026',planned:false},
  {title:'Fertilisation',plot:'Parcelle P-01',date:'18 nov. 2026',planned:true}
];
@Injectable({providedIn:'root'})
export class AtlasRecords {
  readonly archivedPlots=signal<AtlasPlot[]>([]);
  readonly plots=signal<AtlasPlot[]>([
    {code:'P-01',hectares:15,crop:'Blé tendre',state:'Saine',icon:'wheat'},
    {code:'P-02',hectares:20,crop:'Olivier',state:'Saine',icon:'olive'},
    {code:'P-03',hectares:12.5,crop:'Oranger',state:'À surveiller',icon:'orange'},
    {code:'P-04',hectares:18,crop:'Vigne',state:'Saine',icon:'grapes'},
    {code:'P-05',hectares:14,crop:'Maïs',state:'À risque',icon:'corn'}
  ]);
}
