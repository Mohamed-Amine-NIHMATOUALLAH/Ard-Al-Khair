import { RouterLink } from '@angular/router';
import { LocalizePipe } from '../../localize.pipe';
import { AtlasRecords } from './atlas-data';
import { Component, inject, input, output } from '@angular/core';
import { MapViewport } from '../../map-viewport';
import { atlasZones } from './atlas-geometry';
@Component({imports:[RouterLink,LocalizePipe],selector:'app-atlas-map',standalone:true,templateUrl:'./atlas-map.component.html',styleUrl:'./atlas-map.component.scss'})
export class AtlasMapComponent extends MapViewport {
  readonly farmId=input.required<string>();
  readonly mapWidth=942;
  readonly mapHeight=446;
  readonly records=inject(AtlasRecords);
  known(code:string){return this.records.plots().some(p=>p.code===code);}
  readonly zones=atlasZones;
  readonly detail=output<string>();
  get zone(){return this.zones.find(z=>z.key===this.selected());}
}
