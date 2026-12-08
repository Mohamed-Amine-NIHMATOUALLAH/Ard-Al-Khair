import { LocalizePipe } from '../../localize.pipe';
import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MapViewport } from '../../map-viewport';
import { healthyZones } from '../parcelle-saine/zones';
import { detailZones } from './zones';

@Component({selector:'app-detail-map',standalone:true,imports:[LocalizePipe,RouterLink],templateUrl:'./detail-map.component.html',styleUrl:'./detail-map.component.scss'})
export class DetailMapComponent extends MapViewport {
  readonly healthy=input(false);
  get mapWidth(){return this.healthy()?664:698;}
  get mapHeight(){return this.healthy()?248:247;}
  get zones(){return this.healthy()?healthyZones:detailZones;}
  get active(){return this.zones.find(z=>z.key===this.selected());}
  get transform(){
    const offset=this.offset();
    const x=this.mapWidth/2,y=this.mapHeight/2;
    return 'translate('+(x+offset.x)+' '+(y+offset.y)+') scale('+this.zoom()+') translate('+(-x)+' '+(-y)+')';
  }
}
