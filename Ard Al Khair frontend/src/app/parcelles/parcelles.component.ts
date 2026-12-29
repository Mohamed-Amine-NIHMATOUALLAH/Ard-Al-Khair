import { DashboardLanguage } from '../dashboard-language';
import { StandardSelectDirective } from '../standard-select.directive';
import { currentSoil, textures } from '../pages/ferme/soil';
import { LocalizePipe } from '../localize.pipe';
import { Component, ElementRef, inject, ViewChild } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { IconComponent } from '../icon.component';
import { AtlasRecords } from '../pages/ferme/atlas-data';
import { FarmDirectory } from '../pages/exploitations/farm-data';
import { farmScreens } from '../screen/farm-data';
import { assignable, mapZones, MapZone } from './zones';
import { runtimePanelEnabled } from '../runtime';
import { ParcelDirectoryComponent } from './parcel-directory.component';

@Component({standalone:true,imports:[StandardSelectDirective,LocalizePipe,IconComponent,RouterLink,ParcelDirectoryComponent],templateUrl:'./parcelles.component.html',styleUrl:'./parcelles.component.scss'})
export class ParcellesComponent {
  readonly preview = runtimePanelEnabled;
  readonly records=inject(AtlasRecords);
  readonly directory=inject(FarmDirectory);
  readonly assets='assets/images/cartographie/';
  readonly zones=mapZones;
  readonly assignable=assignable;
  private readonly language=inject(DashboardLanguage);
  archive(){
    const plot=this.record;
    if(!plot || !window.confirm(this.language.text('Archiver cette parcelle de démonstration ?')))return;
    this.records.archivedPlots.update(rows=>[...rows,plot]);
    this.records.plots.update(rows=>rows.filter(p=>p.code!==plot.code));
    this.filter('Exploitation',this.filters['Exploitation']);
  }
  association='';
  readonly route=inject(ActivatedRoute);
  constructor(){
    if (!this.preview) return;
    this.route.queryParamMap.pipe(takeUntilDestroyed()).subscribe(params=>{
    const farm=params.get('exploitation'), code=params.get('parcelle');
    if(farm || code){
      this.filter('Exploitation',farm && this.directory.farms().some(f=>f.id===farm)?farm:'');
      if(this.rows.some(p=>p.code===code))this.select(code!);
      else {this.code='';this.key='';}
    }
    });
  }
  zoneCode(z:MapZone){
    return this.records.plots().find(p=>p.zoneKeys?.includes(z.key))?.code ?? z.code;
  }
  get availableZone(){
    const z=this.zones.find(item=>item.key===this.key);
    return z && assignable(z) && !this.record && !this.records.archivedPlots().some(p=>p.code===z.code || p.zoneKeys?.includes(z.key)) ? z : undefined;
  }
  associate(){
    const zone=this.availableZone;
    const plot=this.rows.find(p=>p.code===this.association);
    if(!zone || !plot)return;
    this.records.plots.update(rows=>rows.map(p=>p===plot?{...p,zoneKeys:[...(p.zoneKeys??[]),zone.key]}:p));
    this.select(plot.code,zone.key);
  }

  readonly fields=['Exploitation','Culture','État'];
  readonly icons=['house','crop','layers'];
  readonly demoFacts=new Map(farmScreens['parcelles'].panels[1].rows?.map(row=>[row[0],row[1]]));
  readonly statuses=['Saine','À surveiller','À risque','Non déterminé'];
  readonly healthColors:Record<string,string>={'Saine':'#43A638','À surveiller':'#E8B72F','À risque':'#D74C43','Non déterminé':'#94A3B8'};
  filters:Record<string,string>={'Exploitation':'atlas','Culture':'Toutes','État':'Tous'};
  tab='Carte';
  code='P-02';
  key='centre-nord';
  zoom=1;
  dx=0;
  dy=0;
  menu=false;
  editing=false;
  draft:number[][]=[];
  saved=new Map<string,string>();
  @ViewChild('mapBox') mapBox?:ElementRef<HTMLElement>;
  @ViewChild('layer') layer?:ElementRef<SVGGElement>;
  private pointer?:{x:number;y:number;id:number;vertex:number};
  private dragged=false;
  get farm(){return this.directory.farms().find(f=>f.id===this.filters['Exploitation']);}
  get rows(){return this.records.plots().filter(p=>(this.filters['Exploitation']==='Toutes'||(p.farmId??'atlas')===this.filters['Exploitation'])&&(this.filters['Culture']==='Toutes'||p.crop===this.filters['Culture'])&&(this.filters['État']==='Tous'||p.state===this.filters['État']));}
  get atlasVisible(){return this.filters['Exploitation']==='atlas'&&!!this.farm;}
  get unrestricted(){return this.atlasVisible && this.filters['Culture']==='Toutes' && this.filters['État']==='Tous';}
  visible(z:MapZone){return this.unrestricted||this.rows.some(p=>p.code===this.zoneCode(z));}
  get record(){return this.rows.find(p=>p.code===this.code);}
  count(state:string){return this.rows.filter(p=>state==='Non déterminé'?!this.healthColors[p.state]:p.state===state).length;}
  healthClass(state:string){return {'Saine':'healthy','À surveiller':'watch','À risque':'risk','Non déterminé':'unknown'}[state]??'unknown';}
  parcelHealth(z:MapZone){const plot=this.records.plots().find(p=>p.zoneKeys?.includes(z.key)||p.code===z.code);return plot?.state??'Non déterminé';}
  parcelColor(z:MapZone){return z.code?this.healthColors[this.parcelHealth(z)]??this.healthColors['Non déterminé']:z.color;}
  modeChange(value:string){
    this.tab=value;this.editing=false;this.menu=false;
    if(!this.record && this.rows.length)this.filter('Exploitation',this.filters['Exploitation']);
  }
  get facts(){
    const r=this.record; const detail=(name:string)=>this.farm?.id==='atlas'&&this.code==='P-02'?this.demoFacts.get(name):undefined;
    return [['farm','Exploitation',this.farm?.name],['area','Superficie',r && r.hectares.toFixed(1)+' ha'],['culture','Culture actuelle',r?.crop],['variety','Variété',detail('Variété')],['soil','Type de sol',textures[currentSoil(r).texture]],['water','Irrigation',r?.irrigation||detail('Irrigation')]];
  }
  options(field:string){
    if(field==='Exploitation')return [...this.directory.farms().map(f=>[f.id,f.name]),['Toutes','Toutes']];
    const plots=this.records.plots().filter(p=>(p.farmId??'atlas')===this.filters['Exploitation']);
    const values=field==='Culture'?['Toutes',...new Set(plots.map(p=>p.crop))]:['Tous',...new Set(plots.map(p=>p.state))];
    return values.map(v=>[v,v]);
  }
  resetFilters(){
    this.filters={'Exploitation':'atlas','Culture':'Toutes','État':'Tous'};
    this.filter('Exploitation','atlas');
  }
  filter(field:string,value:string){
    this.filters[field]=value;
    if(field==='Exploitation'&&!this.atlasVisible){this.filters['Culture']='Toutes';this.filters['État']='Tous';}
    const current=this.zones.find(z=>z.key===this.key);
    const row=this.rows.find(p=>p.code===this.code)??this.rows[0];
    this.code=row?.code??'';
    this.key=(current && this.zoneCode(current)===this.code && this.code ? current : this.zones.find(z=>this.code && this.zoneCode(z)===this.code))?.key??'';
    this.menu=false;this.editing=false;this.reset();
  }
  select(code:string,key?:string){
    if(!key)this.reset();
    this.code=code;this.key=key??this.zones.find(z=>this.zoneCode(z)===code && code)?.key??'';
    this.association='';this.tab='Carte';this.menu=false;this.editing=false;
  }
  marker(z:MapZone){if(!this.dragged&&!this.editing)this.select(this.zoneCode(z),z.key);}
  labelPosition(z:MapZone,axis:0|1){
    if(z.code)return axis===0?z.x:z.y;
    const coordinates=z.points.split(' ').map(point=>Number(point.split(',')[axis]));
    return (Math.min(...coordinates)+Math.max(...coordinates))/2;
  }
  points(z:MapZone){return this.editing&&this.key===z.key?this.draft.map(p=>p.join(',')).join(' '):this.saved.get(z.key)??z.points;}
  edit(){
    const z=this.zones.find(z=>z.key===this.key);if(!z)return;
    this.draft=this.points(z).split(' ').map(pair=>pair.split(',').map(Number));this.editing=true;this.menu=false;
  }
  finish(save:boolean){if(save)this.saved.set(this.key,this.draft.map(p=>p.join(',')).join(' '));this.editing=false;}
  get transform(){return 'translate('+(461.5+this.dx)+' '+(277.5+this.dy)+') scale('+this.zoom+') translate(-461.5 -277.5)';}
  reset(){this.zoom=1;this.dx=this.dy=0;}
  resize(step:number){this.zoom=Math.max(1,Math.min(4,this.zoom+step));this.pan(0,0);}
  pan(x:number,y:number){const clamp=(v:number,max:number)=>Math.max(-max,Math.min(max,v));this.dx=clamp(this.dx+x,(this.zoom-1)*461.5);this.dy=clamp(this.dy+y,(this.zoom-1)*277.5);}
  down(e:PointerEvent,vertex=-1){
    if(!e.isPrimary||e.button!==0)return;
    this.dragged=false;this.pointer={x:e.clientX,y:e.clientY,id:e.pointerId,vertex};
    if(vertex>=0){e.stopPropagation();(e.currentTarget as Element).setPointerCapture(e.pointerId);}
  }
  move(e:PointerEvent){
    const drag=this.pointer;if(!drag||e.pointerId!==drag.id||!e.buttons)return;
    if(drag.vertex>=0){
      const matrix=this.layer?.nativeElement.getScreenCTM();if(!matrix)return;
      const point=new DOMPoint(e.clientX,e.clientY).matrixTransform(matrix.inverse());this.vertex(drag.vertex,point.x,point.y);return;
    }
    const x=e.clientX-drag.x,y=e.clientY-drag.y;
    if(!this.dragged && Math.abs(x)+Math.abs(y)<4)return;
    this.dragged=true;(e.currentTarget as Element).setPointerCapture(e.pointerId);
    const svg=e.currentTarget as SVGSVGElement;const scale=svg.getScreenCTM()?.a??1;
    this.pan(x/scale,y/scale);drag.x=e.clientX;drag.y=e.clientY;
  }
  up(){this.pointer=undefined;}
  private vertex(i:number,x:number,y:number){this.draft[i]=[Math.max(0,Math.min(923,x)),Math.max(0,Math.min(555,y))];}
  keyboard(e:KeyboardEvent,index=-1){
    const delta:Record<string,[number,number]>={ArrowLeft:[-1,0],ArrowRight:[1,0],ArrowUp:[0,-1],ArrowDown:[0,1]};
    const step=delta[e.key];
    if(step){if(index>=0)this.vertex(index,this.draft[index][0]+step[0],this.draft[index][1]+step[1]);else this.pan(step[0]*30,step[1]*30);}
    else if(e.key==='Home')this.reset();else if(['+','=','-'].includes(e.key))this.resize(e.key==='-'?-.25:.25);else return;
    e.preventDefault();e.stopPropagation();
  }
  async fullscreen(){if(document.fullscreenElement)await document.exitFullscreen();else await this.mapBox?.nativeElement.requestFullscreen();}
}

