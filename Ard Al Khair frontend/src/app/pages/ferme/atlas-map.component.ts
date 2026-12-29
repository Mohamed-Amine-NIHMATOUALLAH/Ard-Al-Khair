import { RouterLink } from '@angular/router';
import { LocalizePipe } from '../../localize.pipe';
import { AtlasRecords } from './atlas-data';
import { Component, computed, inject, input, output } from '@angular/core';
import { MapViewport } from '../../map-viewport';
import { atlasZones } from './atlas-geometry';
@Component({imports:[RouterLink,LocalizePipe],selector:'app-atlas-map',standalone:true,templateUrl:'./atlas-map.component.html',styleUrl:'./atlas-map.component.scss'})
export class AtlasMapComponent extends MapViewport {
  readonly farmId=input.required<string>();
  readonly mapWidth=942;
  readonly mapHeight=446;
  readonly records=inject(AtlasRecords);
  known(code:string){return this.records.plots().some(p=>p.code===code);}
  readonly zones=computed(()=>{
    if(this.farmId()==='atlas')return atlasZones;
    const plots=this.records.plots().filter(p=>(p.farmId??'atlas')===this.farmId());
    return atlasZones.filter(z=>z.code).slice(0,plots.length).map((z,i)=>({...z,code:plots[i]?.code??''}));
  });
  readonly detail=output<string>();
  get zone(){return this.zones().find(z=>z.key===this.selected());}
}
