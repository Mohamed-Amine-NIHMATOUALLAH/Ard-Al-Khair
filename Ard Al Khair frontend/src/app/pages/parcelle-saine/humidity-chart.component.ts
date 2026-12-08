import { StandardSelectDirective } from '../../standard-select.directive';
import { LocalizePipe } from '../../localize.pipe';
import { Component, computed, input, signal } from '@angular/core';
import { ParcelHealthSnapshot } from './health-data';

@Component({imports:[StandardSelectDirective,LocalizePipe],selector:'app-humidity-chart',standalone:true,templateUrl:'./humidity-chart.component.html',styleUrl:'./humidity-chart.component.scss'})
export class HumidityChartComponent {
  readonly readings=input.required<ParcelHealthSnapshot['humidity']>();
  readonly period=signal(7);
  readonly active=signal<number|null>(null);
  readonly ticks=[40,30,20,10];
  readonly points=computed(()=>{
    const rows=this.readings().slice(-this.period());
    return rows.map((r,i)=>({...r,x:60+i*512/Math.max(1,rows.length-1),y:this.y(r.value)}));
  });
  readonly line=computed(()=>{
    const points=this.points();if(!points.length)return '';
    let path='M '+points[0].x+' '+points[0].y;
    for(let i=1;i<points.length;i++){
      const a=points[i-1],b=points[i],mid=(a.x+b.x)/2;
      path+=' C '+mid+' '+a.y+' '+mid+' '+b.y+' '+b.x+' '+b.y;
    }
    // The reference continues to the frame edge beyond the last labelled date.
    return path+' C 600 '+points[points.length-1].y+' 630 60 650 58';
  });
  readonly focused=computed(()=>this.points()[this.active()??-1]);
  y(value:number){return 122-(value-10)*3.7;}
  setPeriod(days:number){this.period.set(days);this.active.set(null);}
  navigate(event:KeyboardEvent,index:number){
    const points=this.points();
    const next=event.key==='ArrowRight'?Math.min(index+1,points.length-1):event.key==='ArrowLeft'?Math.max(index-1,0):event.key==='Home'?0:event.key==='End'?points.length-1:-1;
    if(next<0)return;event.preventDefault();
    (event.currentTarget as Element).parentElement?.querySelector<SVGElement>('[data-index="'+next+'"]')?.focus();
  }
}
