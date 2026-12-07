import { Component, computed, effect, ElementRef, inject, signal, viewChild } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { IconComponent } from '../../icon.component';
import { FarmDirectory, samples, regionLabel } from '../exploitations/farm-data';
import { activities, AtlasRecords, cropShares } from './atlas-data';
import { AtlasMapComponent } from './atlas-map.component';
import { AtlasPlotsComponent } from './atlas-plots.component';
import { AuthService } from '../../core/auth.service';
import { ParcelApiService } from '../../core/parcel-api.service';
import { ParcelDto } from '../../core/parcel-api.config';
import { HttpErrorResponse } from '@angular/common/http';

@Component({standalone:true,imports:[FormsModule,RouterLink,IconComponent,AtlasPlotsComponent,AtlasMapComponent],templateUrl:'./ferme.component.html',styleUrl:'./ferme.component.scss'})
export class FermeComponent {
  private readonly directory=inject(FarmDirectory);
  private readonly router=inject(Router);
  readonly auth=inject(AuthService);
  private readonly parcelApi=inject(ParcelApiService);
  readonly records=inject(AtlasRecords);
  readonly farm=computed(()=>this.directory.farms().find(f=>f.id==='atlas'));
  readonly section=signal('overview');
  readonly menu=signal(false);
  readonly mode=signal<'edit'|'delete'|'add'|'plot'|'parcel-edit'|'parcel-delete'|'demo'>('demo');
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
  readonly activeApiParcel=computed(()=>this.records.plots().find(p=>p.code===this.activeCode()&&p.remoteId));
  readonly parcelCount=computed(()=>this.auth.authenticated()?this.apiParcels().length:(this.farm()?.plots??0));
  readonly parcelArea=computed(()=>this.auth.authenticated()?this.apiParcels().reduce((sum,p)=>sum+p.superficieHectares,0):(this.farm()?.hectares??0));
  readonly apiLoading=signal(false);
  readonly apiError=signal('');
  private readonly apiParcels=signal<ParcelDto[]>([]);
  readonly icons='assets/images/ferme-al-atlas/';
  draft={name:'',region:'',ha:1,crop:'Blé tendre'};
  constructor(){
    effect(()=>{
      if(!this.auth.authenticated()) { this.apiParcels.set([]); return; }
      this.apiLoading.set(true);this.apiError.set('');
      this.parcelApi.list().subscribe({
        next: parcels=>{this.apiParcels.set(parcels);this.records.plots.set(parcels.map((p,i)=>this.toAtlasPlot(p,i)));this.apiLoading.set(false);},
        error: (error:HttpErrorResponse)=>{this.apiLoading.set(false);this.apiError.set(error.status===401||error.status===403?'Jeton refusé par le service. Vérifiez le client Keycloak et son audience.':'Impossible de joindre le service des parcelles.');}
      });
    });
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
    if(code==='P-02'&&!this.records.plots().some(plot=>plot.code===code&&plot.remoteId)){void this.router.navigate(['/parcelle']);return;}
    this.activeCode.set(code);void this.router.navigate([], {queryParams:{parcelle:code}});
  }
  open(mode:'edit'|'delete'|'add'|'demo'){
    this.menu.set(false);this.mode.set(mode);const f=this.farm()??samples[0];
    this.draft={name:mode==='add'?'':f.name,region:f.region,ha:mode==='add'?1:f.hectares,crop:'Blé tendre'};
    this.dialog()?.nativeElement.showModal();
  }
  openParcel(mode:'parcel-edit'|'parcel-delete', code:string){
    const parcel=this.records.plots().find(row=>row.code===code);
    if(!parcel?.remoteId)return;
    this.activeCode.set(code);this.mode.set(mode);
    this.draft={name:parcel.name??parcel.crop,region:parcel.localisation??'',ha:parcel.hectares,crop:parcel.crop};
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
      if(this.auth.authenticated()){
        const name=this.draft.name.trim()||`Parcelle ${String(this.apiParcels().length+1).padStart(2,'0')}`;
        this.parcelApi.create({nom:name,superficieHectares:this.draft.ha,localisation:this.draft.region.trim(),latitude:null,longitude:null})
          .subscribe({next: parcel=>{const updated=[...this.apiParcels(),parcel];this.apiParcels.set(updated);this.records.plots.set(updated.map((p,i)=>this.toAtlasPlot(p,i)));this.directory.save({...f,plots:updated.length,hectares:updated.reduce((sum,p)=>sum+p.superficieHectares,0)});this.close();},error:(error:HttpErrorResponse)=>this.apiError.set(error.status===401?'Session expirée. Reconnectez-vous.':'Échec de création de la parcelle.')});
        return;
      }
      const code='P-'+String(f.plots+1).padStart(2,'0');
      const icons:Record<string,string>={'Blé tendre':'wheat',Olivier:'olive',Oranger:'orange',Vigne:'grapes','Maïs':'corn'};
      this.records.plots.update(rows=>[...rows,{code,hectares:this.draft.ha,crop:this.draft.crop,state:'Saine',icon:icons[this.draft.crop]}]);
      this.directory.save({...f,plots:f.plots+1});this.section.set('plots');
    }else if(this.mode()==='parcel-edit'){
      const row=this.records.plots().find(item=>item.code===this.activeCode());
      if(!row?.remoteId||row.version===undefined)return;
      this.parcelApi.update(row.remoteId,row.version,{nom:this.draft.name.trim(),superficieHectares:this.draft.ha,localisation:this.draft.region.trim()||'Non renseignée',latitude:null,longitude:null})
        .subscribe({next:parcel=>this.replaceApiParcel(parcel),error:(error:HttpErrorResponse)=>this.apiError.set(error.status===409?'Cette parcelle a été modifiée ailleurs. Rechargez la liste.':'Échec de modification de la parcelle.')});
      return;
    }else if(this.mode()==='parcel-delete'){
      const row=this.records.plots().find(item=>item.code===this.activeCode());
      if(!row?.remoteId)return;
      this.parcelApi.remove(row.remoteId).subscribe({next:()=>{const updated=this.apiParcels().filter(parcel=>parcel.id!==row.remoteId);this.apiParcels.set(updated);this.records.plots.set(updated.map((parcel,index)=>this.toAtlasPlot(parcel,index)));this.close();},error:()=>this.apiError.set('Échec de suppression de la parcelle.')});
      return;
    }
    this.close();
  }
  signIn(){void this.auth.login();}
  signOut(){this.auth.logout();this.apiError.set('');this.records.plots.set([]);}
  private toAtlasPlot(parcel:ParcelDto,index:number){
    return {code:`P-${String(index+1).padStart(2,'0')}`,hectares:parcel.superficieHectares,crop:'—',name:parcel.nom,localisation:parcel.localisation,state:'Saine',icon:'olive',remoteId:parcel.id,version:parcel.version};
  }
  private replaceApiParcel(parcel:ParcelDto){
    const updated=this.apiParcels().map(item=>item.id===parcel.id?parcel:item);this.apiParcels.set(updated);this.records.plots.set(updated.map((item,index)=>this.toAtlasPlot(item,index)));this.close();
  }
  remove(){this.directory.farms.update(rows=>rows.filter(f=>f.id!=='atlas'));this.close();void this.router.navigate(['/exploitations']);}
}
