import { currentSoil, textures } from '../ferme/soil';
import { LocalizePipe } from '../../localize.pipe';
import { Component, ElementRef, input, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AtlasPlot } from '../ferme/atlas-data';
import { DetailMapComponent } from '../parcelle/detail-map.component';
import { farmScreens } from '../../screen/farm-data';
import { healthyP02, ParcelHealthSnapshot } from './health-data';
import { HumidityChartComponent } from './humidity-chart.component';

@Component({selector:'app-health-overview',standalone:true,imports:[LocalizePipe,RouterLink,DetailMapComponent,HumidityChartComponent],templateUrl:'./health-overview.component.html',styleUrl:'./health-overview.component.scss'})
export class HealthOverviewComponent {
  readonly plot=input.required<AtlasPlot>();
  readonly archived=input(false);
  readonly assets='assets/images/parcelle-saine/';
  readonly detailAssets='assets/images/detail-p02/';
  readonly health=healthyP02;
  private readonly attributes=new Map(farmScreens['parcelle-saine'].panels[1].rows?.map(r=>[r[0],r[1]]));
  readonly chosen=signal<ParcelHealthSnapshot['recommendations'][number]|null>(null);
  readonly dialog=viewChild.required<ElementRef<HTMLDialogElement>>('advice');
  get info(){
    const plot=this.plot();
    return [['code','Code',plot.code],['area','Superficie',plot.hectares.toFixed(1)+' ha'],['meta-crop','Culture actuelle',plot.crop],
      ['date','Date de plantation',this.attributes.get('Date de plantation')],['status','Variété',this.attributes.get('Variété')],
      ['organic','Type de sol',textures[currentSoil(plot).texture]],['status','Statut',this.archived()?'Archivée':plot.state]];
  }
  consult(item:ParcelHealthSnapshot['recommendations'][number]){this.chosen.set(item);this.dialog().nativeElement.showModal();}
}
