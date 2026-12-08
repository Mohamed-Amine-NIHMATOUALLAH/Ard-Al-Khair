import { DashboardDemo } from './dashboard-demo';
import { AtlasRecords } from '../ferme/atlas-data';
import { FarmDirectory } from '../exploitations/farm-data';
import { StandardSelectDirective } from '../../standard-select.directive';
import { Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { DashboardLanguage, languages } from '../../dashboard-language';

@Component({
  standalone: true,
  imports: [StandardSelectDirective, RouterLink],
  templateUrl: './tableau-de-bord.component.html',
  styleUrl: './tableau-de-bord.component.scss'
})
export class TableauDeBordComponent {
  readonly i18n = inject(DashboardLanguage);
  t(key: string) { return this.i18n.text(key); }
  readonly art = 'assets/images/dashboard/';
  private warmedVariant = '';
  warmBanners() {
    const variant = matchMedia('(max-width: 700px)').matches ? '-mobile' : '-desktop';
    if (variant === this.warmedVariant) return;
    this.warmedVariant = variant;
    for (const {code} of languages) {
      if (code === this.i18n.selected()) continue;
      const image = new Image();
      image.fetchPriority = 'low';
      image.src = this.art + 'welcome-banner-' + code + (variant === '-mobile' ? variant : '') + '.webp';
    }
  }
  private readonly directory=inject(FarmDirectory);
  get plotCount(){return this.directory.farms().reduce((sum,f)=>sum+f.plots,0);}
  get kpis(){const farms=this.directory.farms();return [
    {label:'Exploitations', value:String(farms.length), icon:'farm', growth:'+0%', route:'exploitations'},
    {label:'Parcelles', value:String(this.plotCount), icon:'field', growth:'+8% ↑', route:'parcelles'},
    {label:'Cultures', value:String(farms.reduce((sum,f)=>sum+f.crops,0)), icon:'plant', growth:'+12% ↑', route:'cultures'},
    {label:'Surface totale', value:farms.reduce((sum,f)=>sum+f.hectares,0).toFixed(1)+' ha', icon:'area', growth:'', route:'parcelles'}
  ];
  }
  private readonly records=inject(AtlasRecords);
  get states(){
    const rows=this.directory.farms().some(f=>f.id==='atlas')?this.records.plots():[];
    return ['Saine','À surveiller','À risque'].map((label,i)=>({
      label,color:['#269e1b','#ffb400','#ff403c'][i],count:rows.filter(p=>p.state===label).length
    }));
  }
  get knownCount(){return this.states.reduce((sum,s)=>sum+s.count,0);}
  get donut(){
    let end=0;
    if(!this.knownCount)return '#e5e5e5';
    return 'conic-gradient('+this.states.map(s=>{
      const start=end; end+=100*s.count/this.knownCount;
      return s.color+' '+start+'% '+end+'%';
    }).join(',')+')';
  }
  readonly demo=inject(DashboardDemo);
  readonly days = signal(7);
  readonly info = signal(false);
  readonly focused = signal<number | null>(null);
  readonly active = signal<number | null>(null);

  get series() {
    const offset = 7-this.days();
    return this.demo.values.slice(offset).map((value,i)=>({
      x:60+i*410/(this.days()-1), y:141-(value-20)*6.2, value, day:10+i+offset
    }));
  }
  inspectSegment(event: PointerEvent) {
    const svg = (event.currentTarget as SVGPolylineElement).ownerSVGElement;
    const matrix = svg?.getScreenCTM();
    if (!matrix) return;
    const x = new DOMPoint(event.clientX,event.clientY).matrixTransform(matrix.inverse()).x;
    const nearest = this.series.reduce((a,b) => Math.abs(x-a.x) <= Math.abs(x-b.x) ? a : b);
    this.active.set(nearest.day);
  }
  get points() {return this.series.map(p=>p.x+','+p.y).join(' ');}
  period(value:string) { this.days.set(Number(value)); this.active.set(null); }
}
