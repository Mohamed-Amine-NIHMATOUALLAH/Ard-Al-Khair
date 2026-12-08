import { LocalizePipe } from '../localize.pipe';
import { Component, computed, input, signal } from '@angular/core';

interface Series { name:string; color:string; values:number[]; unit:string; right?:boolean }
interface Plot { labels:string[]; min:number; max:number; step:number; series:Series[]; threshold?:number; selectable?:boolean }
const days = (first:number) => Array.from({length:7},(_,i)=>(first+i)+' nov.');
const line = (name:string,color:string,unit:string,values:number[],right=false):Series => ({name,color,unit,values,right});
const soil = (values:number[]) => line('Humidité du sol','#168217','%',values);
const temp = (name:string,color:string,values:number[])=>line(name,color,'°C',values);

@Component({imports:[LocalizePipe],
  selector:'app-series-chart',
  standalone:true,
  templateUrl:'./series-chart.component.html',
  styleUrl:'./series-chart.component.scss'
})
export class SeriesChartComponent {
  readonly route = input.required<string>();
  readonly tab = input('');
  readonly disabled = signal<readonly string[]>([]);
  readonly enabled = signal<readonly string[]>([]);
  readonly plot = computed<Plot>(() => {
    const route=this.route(), tab=this.tab();
    if (route==='mesures') return {
      labels:['01 oct.','05 oct.','10 oct.','15 oct.','20 oct.','25 oct.','30 oct.','04 nov.','09 nov.','15 nov.'],min:10,max:40,step:5,
      series:[soil([17,17.2,19,17.8,18.8,17.8,20.8,18.5,17.2,17.8]), line('Température','#ef8900','°C',[23.3,23.7,23.3,25.6,24.7,24.4,26,24.8,25.1,25.4],true)]
    };
    if (route==='historique-meteo' || route==='evolution-meteo') {
      if(tab==='Précipitations') return {labels:days(15), min:0,max:4,step:1,series:[line('Précipitations','#318ada','mm',[0,0,0,2,0,0,0])]};
      const history=route==='historique-meteo';
      return {labels:history?['01 oct.','08 oct.','15 oct.','22 oct.','29 oct.','05 nov.','12 nov.']:days(15),min:history?5:10,max:35,step:5,
        series:[temp('Température maximale','#e54c29',history?[27,30,28,26,23.5,24,23.5]:[26,27.5,26.3,25,26,24.8,26.5]),temp('Température minimale','#1987d1',history?[14,15.5,14.6,13,13,12.5,12]:[14,14.7,14.3,14.7,15.7,15.4,15.2])]};
    }
    if(['irrigation','recalcul','previsions-irrigation'].includes(route)){
      if(tab.includes('vapotranspiration'))return {labels:days(15),min:0,max:6,step:1,series:[line('ET₀','#bc7520','mm/j',[4.8,4.5,4.7,4.9,4.8,4.6,4.8])]};
      if(tab.includes('récipitations')||tab.includes('météo'))return {labels:days(15),min:0,max:4,step:1,series:[line('Précipitations','#2887c2','mm',[0,0,0,2,0,0,0])]};
      if(tab.includes('besoins')||tab.includes('Besoins'))return {labels:days(15),min:0,max:30,step:5,series:[line('Besoin en eau','#177724','mm',[28,26,24,22,20,19,21])]};
      return {labels:days(15),min:10,max:40,step:5,threshold:20,series:[soil([34,31.5,28,24,20,18.7,21])]};
    }
    if(route==='tableau-de-bord')return {labels:days(10),min:20,max:40,step:5,series:[soil([35,28,26,31,32,28,27])]};
    return {labels:days(9),min:10,max:40,step:5,selectable:true,series:[
      soil([18,18.2,20,18.6,22,20,18.2]),temp('Température','#ec8b25',[23.2,23.4,24,23.5,25,24.7,24.6]),
      line('Humidité de l’air','#429fd2','%',[51,56,55,57,57,55,56]),
      line(route==='capteurs'?'Conductivité (EC)':'Précipitations','#9571ca',route==='capteurs'?'dS/m':'mm',route==='capteurs'?[1.2,1.3,1.1,1.2,1.3,1.2,1.2]:[0,0,0,0,0,0,0])
    ]};
  });
  readonly showing = computed(()=>this.plot().series.filter((s,i)=>this.on(s,i)));
  readonly range = computed(()=>{
    const plot=this.plot(),values=this.showing().flatMap(s=>s.right?[]:s.values);
    return {min:Math.min(plot.min,Math.floor(Math.min(...values)/plot.step)*plot.step),max:Math.max(plot.max,Math.ceil(Math.max(...values)/plot.step)*plot.step)};
  });
  readonly ticks = computed(()=>{const {min,max}=this.range(), step=this.plot().step;return Array.from({length:1+(max-min)/step},(_,i)=>min+i*step);});
  on(s:Series,i:number):boolean {return this.plot().selectable && i>0?this.enabled().includes(s.name):!this.disabled().includes(s.name);}
  toggle(s:Series,i:number):void {
    const list=this.plot().selectable && i>0?this.enabled:this.disabled;
    list.update(names=>names.includes(s.name)?names.filter(n=>n!==s.name):[...names,s.name]);
  }
  x(index:number):number {return 52+index*532/(this.plot().labels.length-1);}
  y(value:number,right=false):number {
    const range=right?{min:10,max:34}:this.range();
    return 169-146*(value-range.min)/(range.max-range.min);
  }
  points(series:Series):string {return series.values.map((v,i)=>this.x(i)+','+this.y(v,series.right)).join(' ');}
}
