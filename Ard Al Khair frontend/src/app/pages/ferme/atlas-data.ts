import { Soil, emptySoil } from './soil';
import { Injectable, signal } from '@angular/core';

export interface AtlasPlot { zoneKeys?: string[]; irrigation?: string; soilHistory?:Soil[]; code:string; hectares:number; crop:string; state:string; icon:string }
export const cropShares = [
  {crop:'Olivier',ha:40,color:'#26980b'}, {crop:'Blé tendre',ha:30,color:'#ffbd00'},
  {crop:'Vigne',ha:18,color:'#b856dc'}, {crop:'Oranger',ha:12.5,color:'#ff9800'},
  {crop:'Maïs',ha:14,color:'#64bfff'}, {crop:'Autres',ha:5.5,color:'#e5e5e5'}
];
@Injectable({providedIn:'root'})
export class AtlasRecords {
  readonly archivedPlots=signal<AtlasPlot[]>([]);
  readonly plots=signal<AtlasPlot[]>([
    {code:'P-01',hectares:15,crop:'Blé tendre',state:'Saine',icon:'wheat'},
    {code:'P-02',soilHistory:[{...emptySoil(), texture:'SILTY_CLAY_LOAM',ph:7.4,organic:2.1,drainage:'GOOD',origin:'ESTIMATE'}],hectares:20,crop:'Olivier',state:'Saine',icon:'olive'},
    {code:'P-03',hectares:12.5,crop:'Oranger',state:'À surveiller',icon:'orange'},
    {code:'P-04',hectares:18,crop:'Vigne',state:'Saine',icon:'grapes'},
    {code:'P-05',hectares:14,crop:'Maïs',state:'À risque',icon:'corn'}
  ]);
}
