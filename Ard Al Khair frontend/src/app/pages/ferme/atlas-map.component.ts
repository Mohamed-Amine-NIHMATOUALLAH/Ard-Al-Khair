import { Component, output } from '@angular/core';
import { MapViewport } from '../../map-viewport';
import { atlasZones } from './atlas-geometry';
@Component({selector:'app-atlas-map',standalone:true,templateUrl:'./atlas-map.component.html',styleUrl:'./atlas-map.component.scss'})
export class AtlasMapComponent extends MapViewport {
  readonly mapWidth=942;
  readonly mapHeight=446;
  readonly zones=atlasZones;
  readonly detail=output<string>();
  get zone(){return this.zones.find(z=>z.key===this.selected());}
}
