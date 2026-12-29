import { FarmDirectory } from '../exploitations/farm-data';
import { inject } from '@angular/core';
import { AtlasRecords } from '../ferme/atlas-data';
import { textures, currentSoil } from '../ferme/soil';
import { LocalizePipe } from '../../localize.pipe';
import { Component } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { ScreenComponent } from '../../screen/screen.component';

import { runtimePanelEnabled } from '../../runtime';
import { IrrigationLiveComponent } from './irrigation-live.component';

@Component({
  standalone: true,
  imports: [LocalizePipe,ScreenComponent, NgTemplateOutlet, IrrigationLiveComponent],
  templateUrl: './irrigation.component.html'
})
export class IrrigationComponent {
 readonly preview = runtimePanelEnabled;
 private readonly farms=inject(FarmDirectory);
 private readonly records=inject(AtlasRecords);
 texture(farm:string,code:string){return textures[currentSoil(farm===this.farms.farms().find(f=>f.id==='atlas')?.name?this.records.plots().find(p=>p.code===code):undefined).texture];}
}
