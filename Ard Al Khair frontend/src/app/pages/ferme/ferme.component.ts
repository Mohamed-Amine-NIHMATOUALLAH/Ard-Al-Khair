import { mapZones, assignable } from '../../parcelles/zones';
import { StandardSelectDirective } from '../../standard-select.directive';
import { SoilFormComponent } from './soil-form.component';
import { currentSoil, emptySoil, soilHistory, soilError } from './soil';
import { LocalizePipe } from '../../localize.pipe';
import { Component, computed, effect, ElementRef, inject, signal, viewChild } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { IconComponent } from '../../icon.component';
import { FarmDirectory, samples, regionLabel, resizePlots } from '../exploitations/farm-data';
import { AtlasRecords, cropShares } from './atlas-data';
import { AtlasMapComponent } from './atlas-map.component';
import { DemoState } from '../../screen/demo-state';
import { ScreenDirectory } from '../../screen/screen-directory';
import { AtlasPlotsComponent } from './atlas-plots.component';
import { CropRegister, species } from '../cultures/crop-register';
import { WorkspaceStateService } from '../../workspace-state.service';

@Component({standalone:true,imports:[StandardSelectDirective,SoilFormComponent,LocalizePipe,FormsModule,RouterLink,IconComponent,AtlasPlotsComponent,AtlasMapComponent],templateUrl:'./ferme.component.html',styleUrl:'./ferme.component.scss'})
export class FermeComponent {
  private readonly directory=inject(FarmDirectory);
  private readonly router=inject(Router);
  readonly records=inject(AtlasRecords);
  private readonly crops=inject(CropRegister);
  private readonly workspace=inject(WorkspaceStateService);
  readonly farm=computed(()=>this.directory.farms().find(f=>f.id===(this.parameters()?.get('exploitation')||'atlas')));
  readonly farmPlots=computed(()=>this.records.plots().filter(p=>(p.farmId??'atlas')===this.farm()?.id));
  readonly section=signal('overview');
  readonly menu=signal(false);
  readonly mode=signal<'edit'|'delete'|'add'|'plot'|'demo'>('demo');
  readonly activeCode=signal('');
  readonly dialog=viewChild<ElementRef<HTMLDialogElement>>('dialog');
  private readonly parameters=toSignal(inject(ActivatedRoute).queryParamMap);
  readonly tabs=[['overview','Vue d’ensemble'],['plots','Parcelles'],['info','Informations générales']];
  private readonly demo=inject(DemoState);
  private readonly screens=inject(ScreenDirectory);
  readonly activities=computed(()=>{
    const historical=this.screens.get('interventions').panels[0].rows??[];
    const ownCodes=new Set(this.farmPlots().map(p=>p.code));
    return this.demo.interventionRows(historical).filter(row=>ownCodes.has(row[2])).slice(0,3).map(row=>({
      title:row[1]??'Intervention',plot:row[2]??'Indisponible',date:row[0]??'',
      planned:row[5]?.includes('Planifiée')??false
    }));
  });
  get shares(){
    const totals=new Map<string,number>();
    for(const plot of this.farmPlots())totals.set(plot.crop,(totals.get(plot.crop)??0)+plot.hectares);
    return [...totals].map(([crop,ha])=>({crop,ha,color:cropShares.find(c=>c.crop===crop)?.color??'#e5e5e5'}));
  }
  get total(){return this.shares.reduce((sum,c)=>sum+c.ha,0);}
  get gradient(){
    let end=0;
    return this.total?'conic-gradient('+this.shares.map(c=>{
      const start=end;end+=100*c.ha/this.total;
      return c.color+' '+start+'% '+end+'%';
    }).join(',')+')':'#e5e5e5';
  }
  readonly regionLabel=regionLabel;
  readonly activePlot=computed(()=>this.farmPlots().find(p=>p.code===this.activeCode()));
  readonly icons='assets/images/ferme-al-atlas/';
  draftSoil=emptySoil();
  readonly soilError=soilError;
  draft={name:'',region:'',ha:1,crop:'Blé tendre'};
  private readonly createParams=inject(ActivatedRoute).snapshot.queryParamMap;
  readonly createZone=mapZones.find(z=>z.key===this.createParams.get('zone') && this.createParams.get('exploitation')===this.farm()?.id && assignable(z));
  private zoneAvailable(){
    const z=this.createZone;
    return !!z && ![...this.records.plots(),...this.records.archivedPlots()].some(p=>p.code===z.code || p.zoneKeys?.includes(z.key));
  }
  ngAfterViewInit(){if(this.zoneAvailable())queueMicrotask(()=>this.open('add'));}
  duplicate=false;
  irrigation='';
  constructor(){
    effect(()=>{
      const code=this.parameters()?.get('parcelle');
      const dialog=this.dialog()?.nativeElement;
      if(!dialog)return;
      if(code && this.farmPlots().some(p=>p.code===code)){
        const plot=this.farmPlots().find(p=>p.code===code)!;
        if(!dialog.open){this.draft.ha=plot.hectares;this.draft.crop=plot.crop;}
        this.activeCode.set(code);this.mode.set('plot');this.draftSoil={...currentSoil(this.records.plots().find(p=>p.code===code))};
        if(!dialog.open)dialog.showModal();
      }else if(this.mode()==='plot' && dialog.open){dialog.close();}
    });
  }
  showPlot(code:string){
    this.activeCode.set(code);void this.router.navigate([], {queryParams:{parcelle:code,exploitation:this.farm()?.id},queryParamsHandling:'merge'});
  }
  open(mode:'edit'|'delete'|'add'|'demo'){
    this.menu.set(false);this.mode.set(mode);this.draftSoil=emptySoil();const f=this.farm()??samples[0];
    this.draft={name:f.name,region:f.region,ha:mode==='add'?(this.createZone?0:1):f.hectares,crop:'Blé tendre'};
    if(mode==='add'){this.duplicate=false;this.draft.name=this.createZone?.code??'';this.draft.crop=this.createZone?'':'Blé tendre';this.irrigation='';}
    this.dialog()?.nativeElement.showModal();
  }
  close(){this.dialog()?.nativeElement.close();}
  closed(){if(this.mode()==='plot')void this.router.navigate([],{queryParams:{parcelle:null},queryParamsHandling:'merge',replaceUrl:true});}
  save(){
    const f=this.farm();if(!f)return;
    if(this.mode()==='edit'){
      if(!this.draft.name.trim()||!this.draft.region.trim()||!Number.isFinite(this.draft.ha)||this.draft.ha<=0)return;
      const resized=resizePlots(this.farmPlots(),this.draft.ha);
      if(resized.some(plot=>plot.hectares<=0))return;
      const byCode=new Map(resized.map(plot=>[plot.code,plot]));
      this.records.plots.update(rows=>rows.map(plot=>(plot.farmId??'atlas')===f.id?byCode.get(plot.code)??plot:plot));
      this.directory.save({...f,name:this.draft.name.trim(),region:this.draft.region.trim(),hectares:this.draft.ha});
      this.workspace.record('Exploitation modifiée : '+this.draft.name.trim());
    }else if(this.mode()==='add'){
      if(soilError(this.draftSoil)||!(Number.isFinite(this.draft.ha) && this.draft.ha>0))return;
      const highest=Math.max(samples.find(sample=>sample.id===f.id)?.plots??0,f.plots,...[...this.farmPlots(),...this.records.archivedPlots().filter(p=>(p.farmId??'atlas')===f.id)].map(p=>(Number(p.code.slice(2))||0)));
      if(this.createZone && !this.zoneAvailable())return;
      const code=this.draft.name.trim() || this.createZone?.code || 'P-'+String(highest+1).padStart(2,'0');
      if([...this.records.plots(),...this.records.archivedPlots()].some(p=>p.code.toLowerCase()===code.toLowerCase())){this.duplicate=true;return;}
      const icons:Record<string,string>={'Blé tendre':'wheat',Olivier:'olive',Oranger:'orange',Vigne:'grapes','Maïs':'corn'};
      this.records.plots.update(rows=>[...rows,{farmId:f.id,code,zoneKeys:this.createZone?[this.createZone.key]:[],irrigation:this.irrigation.trim(),soilHistory:soilHistory({},this.draftSoil),hectares:this.draft.ha,crop:this.draft.crop||'Indisponible',state:'À surveiller',icon:icons[this.draft.crop]??'layers'}]);
      this.workspace.record('Parcelle ajoutée : '+code+' · '+f.name);
      const speciesId=species.find(item=>item.name===this.draft.crop)?.id;
      if(speciesId)this.crops.save({id:crypto.randomUUID(),farmId:f.id,plotCode:code,speciesId,planted:new Date().toISOString().slice(0,10),stage:'Croissance',state:'À surveiller',variety:null,campaignId:null});
      this.section.set('plots');
      if(this.createZone)void this.router.navigate(['/parcelles'],{queryParams:{exploitation:f.id,parcelle:code}});
    }
    this.close();
  }
  savePlotSoil(){
    if(soilError(this.draftSoil)||!(this.draft.ha>0))return;
    this.records.plots.update(rows=>rows.map(p=>p.code===this.activeCode()&&(p.farmId??'atlas')===this.farm()?.id?{...p,hectares:this.draft.ha,soilHistory:soilHistory(p,this.draftSoil)}:p));this.close();
  }
  remove(){const farm=this.farm();const id=farm?.id;if(id){this.directory.remove(id);this.records.plots.update(rows=>rows.filter(p=>(p.farmId??'atlas')!==id));for(const row of this.crops.rows().filter(item=>item.farmId===id))this.crops.remove(row.id);this.workspace.record('Exploitation supprimée : '+farm!.name);}this.close();void this.router.navigate(['/exploitations']);}
}
