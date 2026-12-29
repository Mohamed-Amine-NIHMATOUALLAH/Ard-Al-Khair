import { Soil, emptySoil } from './soil';
import { Injectable, signal } from '@angular/core';

export interface AtlasPlot { farmId?:string; zoneKeys?: string[]; irrigation?: string; soilHistory?:Soil[]; code:string; hectares:number; crop:string; state:string; icon:string }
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
    {code:'P-05',hectares:14,crop:'Maïs',state:'À risque',icon:'corn'},
    {farmId:'oued',code:'P-06',hectares:15.5,crop:'Blé tendre',state:'Saine',icon:'wheat'},
    {farmId:'oued',code:'P-07',hectares:15,crop:'Blé tendre',state:'Saine',icon:'wheat'},
    {farmId:'oued',code:'P-08',hectares:15,crop:'Blé tendre',state:'Saine',icon:'wheat'},
    {farmId:'oued',code:'P-09',hectares:15,crop:'Blé tendre',state:'Saine',icon:'wheat'},
    {farmId:'oued',code:'P-10',hectares:15,crop:'Maïs',state:'Saine',icon:'corn'},
    {farmId:'ghazala',code:'P-11',hectares:15,crop:'Oranger',state:'Saine',icon:'orange'},
    {farmId:'ghazala',code:'P-12',hectares:15,crop:'Oranger',state:'Saine',icon:'orange'},
    {farmId:'ghazala',code:'P-13',hectares:15,crop:'Oranger',state:'Saine',icon:'orange'},
    {farmId:'ghazala',code:'P-14',hectares:15,crop:'Olivier',state:'Saine',icon:'olive'},
    {farmId:'amal',code:'P-15',hectares:12.5,crop:'Maïs',state:'Saine',icon:'corn'},
    {farmId:'amal',code:'P-16',hectares:12.5,crop:'Maïs',state:'Saine',icon:'corn'},
    {farmId:'amal',code:'P-17',hectares:12.5,crop:'Vigne',state:'Saine',icon:'grapes'},
    {farmId:'amal',code:'P-18',hectares:12.5,crop:'Vigne',state:'Saine',icon:'grapes'},
    {farmId:'tafilalet',code:'P-19',hectares:12,crop:'Vigne',state:'Saine',icon:'grapes'},
    {farmId:'tafilalet',code:'P-20',hectares:12,crop:'Vigne',state:'Saine',icon:'grapes'},
    {farmId:'tafilalet',code:'P-21',hectares:13,crop:'Vigne',state:'Saine',icon:'grapes'}
  ]);
}
