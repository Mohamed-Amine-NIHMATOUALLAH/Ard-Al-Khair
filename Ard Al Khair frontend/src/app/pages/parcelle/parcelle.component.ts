import { StandardSelectDirective } from '../../standard-select.directive';
import { SoilFormComponent } from '../ferme/soil-form.component';
import { currentSoil, emptySoil, textures, drainages, measures, origins, soilHistory, soilError } from '../ferme/soil';
import { LocalizePipe } from '../../localize.pipe';
import { Component, ElementRef, computed, inject, signal, viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { farmScreens } from '../../screen/farm-data';
import { AtlasRecords } from '../ferme/atlas-data';
import { FarmDirectory, regionLabel } from '../exploitations/farm-data';
import { DetailMapComponent } from './detail-map.component';

@Component({standalone:true,imports:[StandardSelectDirective,SoilFormComponent,LocalizePipe,FormsModule,RouterLink,DetailMapComponent],templateUrl:'./parcelle.component.html',styleUrl:'./parcelle.component.scss'})
export class ParcelleComponent {
  private readonly records=inject(AtlasRecords);
  private readonly directory=inject(FarmDirectory);
  readonly farm=computed(()=>this.directory.farms().find(f=>f.id==='atlas'));
  readonly code='P-02';
  readonly archived=computed(()=>this.records.archivedPlots().some(p=>p.code===this.code));
  readonly plot=computed(()=>[...this.records.plots(),...this.records.archivedPlots()].find(p=>p.code===this.code));
  readonly assets='assets/images/detail-p02/';
  readonly screen=farmScreens['parcelle'];
  readonly tabs=this.screen.tabs??[];
  readonly section=signal(0);
  readonly menu=signal(false);
  readonly action=signal<'edit'|'archive'|'restore'|'demo'>('demo');
  readonly modal=viewChild.required<ElementRef<HTMLDialogElement>>('modal');
  readonly history=(farmScreens['interventions'].panels[0].rows??[]).filter(row=>row[2]===this.code);
  readonly icons=['','meta-crop','meta-area','calendar'];
  readonly infoIcons=['code','area','farm','location','date','status'];
  readonly soilIcons=['type','ph','organic','drainage','slope','irrigation'];
  draftSoil=emptySoil();
  readonly soilError=soilError;
  get soil(){
    const s=currentSoil(this.plot());
    const rows:string[][]=[['Type de sol',textures[s.texture]],['pH',s.ph?.toString()??'Non déterminé'],['Matière organique',s.organic===null?'Non déterminé':s.organic+' %'],['Drainage',drainages[s.drainage]],...(this.screen.panels[3].rows??[]).slice(4)];
    for(const f of measures)if(f.key!=='ph' && f.key!=='organic' && s[f.key]!==null)rows.push([f.label,String(s[f.key])]);
    rows.push(['Provenance',origins[s.origin]]);
    if(s.date)rows.push(['Date de mesure',s.date]);
    if(s.method)rows.push(['Méthode de mesure',s.method]);
    return rows;
  }
  draftArea=0;
  draftState='';
  get area(){return this.plot()?.hectares.toFixed(1)+' ha';}
  get info(){
    const rows=this.screen.panels[1].rows??[];
    return [['Code',this.code],['Superficie',this.area],['Exploitation',this.farm()?.name??'Indisponible'],
      ['Localisation',this.farm()?regionLabel(this.farm()!.region):'Indisponible'],['Date de création',rows.find(r=>r[0]==='Date de création')?.[1]??'Indisponible'],['Statut',this.archived()?'Archivée':this.plot()?.state??'Indisponible']];
  }
  get culture(){
    const orchard=this.screen.panels[2].rows??[];
    return [['Culture',this.plot()?.crop??'Indisponible'],...orchard.slice(1,4),['Densité de plantation','200 arbres/ha'],['État de la culture',this.plot()?.state??'Indisponible']];
  }
  open(action:'edit'|'archive'|'restore'|'demo'){
    this.menu.set(false);this.action.set(action);this.draftSoil={...currentSoil(this.plot())};this.draftArea=this.plot()?.hectares??0;this.draftState=this.plot()?.state??'Saine';this.modal().nativeElement.showModal();
  }
  close(){this.modal().nativeElement.close();}
  apply(){
    const record=this.plot();if(!record)return;
    switch(this.action()){
      case 'edit':
        if(soilError(this.draftSoil)||!Number.isFinite(this.draftArea)||this.draftArea<=0)return;
        this.records.plots.update(rows=>rows.map(p=>p.code===record.code?{...p,soilHistory:soilHistory(p,this.draftSoil),hectares:this.draftArea,state:this.draftState}:p));break;
      case 'archive':
        this.records.archivedPlots.update(rows=>[...rows,record]);this.records.plots.update(rows=>rows.filter(p=>p.code!==record.code));break;
      case 'restore':
        this.records.plots.update(rows=>[...rows,record].sort((a,b)=>a.code.localeCompare(b.code)));this.records.archivedPlots.update(rows=>rows.filter(p=>p.code!==record.code));break;
    }
    this.close();
  }
}
