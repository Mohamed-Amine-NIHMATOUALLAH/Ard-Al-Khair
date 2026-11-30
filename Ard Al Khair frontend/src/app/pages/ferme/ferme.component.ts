import { Component, computed, effect, ElementRef, inject, signal, viewChild } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { IconComponent } from '../../icon.component';
import { FarmDirectory, samples, regionLabel } from '../exploitations/farm-data';
import { activities, AtlasRecords, cropShares } from './atlas-data';
import { AtlasMapComponent } from './atlas-map.component';
import { AtlasPlotsComponent } from './atlas-plots.component';

@Component({standalone:true,imports:[FormsModule,RouterLink,IconComponent,AtlasPlotsComponent,AtlasMapComponent],templateUrl:'./ferme.component.html',styleUrl:'./ferme.component.scss'})
export class FermeComponent {
  private readonly directory=inject(FarmDirectory);
  private readonly router=inject(Router);
  readonly records=inject(AtlasRecords);
  readonly farm=computed(()=>this.directory.farms().find(f=>f.id==='atlas'));
  readonly section=signal('overview');
  readonly menu=signal(false);
  readonly mode=signal<'edit'|'delete'|'add'|'plot'|'demo'>('demo');
  readonly activeCode=signal('');
  readonly dialog=viewChild<ElementRef<HTMLDialogElement>>('dialog');
  private readonly parameters=toSignal(inject(ActivatedRoute).queryParamMap);
  readonly tabs=[['overview','Vue d’ensemble'],['plots','Parcelles'],['info','Informations générales']];
  readonly activities=activities;
  readonly shares=cropShares;
  readonly total=cropShares.reduce((sum,c)=>sum+c.ha,0);
  readonly gradient='conic-gradient('+cropShares.map((c,i)=>{const start=cropShares.slice(0,i).reduce((s,a)=>s+a.ha,0);return c.color+' '+start/this.total*100+'% '+(start+c.ha)/this.total*100+'%';}).join(',')+')';
  readonly regionLabel=regionLabel;
  readonly activePlot=computed(()=>this.records.plots().find(p=>p.code===this.activeCode()));
  readonly icons='assets/images/ferme-al-atlas/';
  draft={name:'',region:'',ha:1,crop:'Blé tendre'};
  constructor(){
    effect(()=>{
      const code=this.parameters()?.get('parcelle');
      const dialog=this.dialog()?.nativeElement;
      if(!dialog)return;
      if(code && /^P-\d+$/.test(code)){
        this.activeCode.set(code);this.mode.set('plot');
        if(!dialog.open)dialog.showModal();
      }else if(this.mode()==='plot' && dialog.open){dialog.close();}
    });
  }
  showPlot(code:string){
    if(code==='P-02'){void this.router.navigate(['/parcelle']);return;}
    this.activeCode.set(code);void this.router.navigate([], {queryParams:{parcelle:code}});
  }
  open(mode:'edit'|'delete'|'add'|'demo'){
    this.menu.set(false);this.mode.set(mode);const f=this.farm()??samples[0];
    this.draft={name:f.name,region:f.region,ha:mode==='add'?1:f.hectares,crop:'Blé tendre'};
    this.dialog()?.nativeElement.showModal();
  }
  close(){this.dialog()?.nativeElement.close();}
  closed(){if(this.mode()==='plot')void this.router.navigate([],{queryParams:{parcelle:null},queryParamsHandling:'merge',replaceUrl:true});}
  save(){
    const f=this.farm();if(!f)return;
    if(this.mode()==='edit'){
      if(!this.draft.name.trim()||!this.draft.region.trim())return;
      this.directory.save({...f,name:this.draft.name.trim(),region:this.draft.region.trim(),hectares:this.draft.ha});
    }else if(this.mode()==='add'){
      const code='P-'+String(f.plots+1).padStart(2,'0');
      const icons:Record<string,string>={'Blé tendre':'wheat',Olivier:'olive',Oranger:'orange',Vigne:'grapes','Maïs':'corn'};
      this.records.plots.update(rows=>[...rows,{code,hectares:this.draft.ha,crop:this.draft.crop,state:'Saine',icon:icons[this.draft.crop]}]);
      this.directory.save({...f,plots:f.plots+1});this.section.set('plots');
    }
    this.close();
  }
  remove(){this.directory.farms.update(rows=>rows.filter(f=>f.id!=='atlas'));this.close();void this.router.navigate(['/exploitations']);}
}
