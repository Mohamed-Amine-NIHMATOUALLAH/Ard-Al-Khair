import { StandardSelectDirective } from '../../standard-select.directive';
import { Component, inject, output } from '@angular/core';
import { NgTemplateOutlet, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { LocalizePipe } from '../../localize.pipe';
import { IconComponent } from '../../icon.component';
import { ScreenComponent } from '../../screen/screen.component';
import { SeriesChartComponent } from '../../screen/series-chart.component';
import { DiseaseImageDirective } from '../../disease-image.directive';
import { Panel } from '../../screen/model';
import { AtlasRecords } from '../ferme/atlas-data';
import { FarmDirectory } from '../exploitations/farm-data';
import { WorkspaceStateService } from '../../workspace-state.service';

@Component({
  selector:'app-screen[interventionFilters]', standalone:true,
  imports:[StandardSelectDirective,NgTemplateOutlet,FormsModule,LocalizePipe,IconComponent,RouterLink,SeriesChartComponent,DiseaseImageDirective,DatePipe],
  templateUrl:'../../screen/screen.component.html',
  styleUrls:['../../screen/screen.component.scss','./intervention-controls.scss']
})
export class InterventionScreenComponent extends ScreenComponent {
  readonly interventionSelected = output<string[]>();
  private readonly farms=inject(FarmDirectory);
  private readonly records=inject(AtlasRecords);
  private readonly workspace=inject(WorkspaceStateService);
  override get options():Record<string,string[]>{
    const rows=this.farmRowsForFilters();
    const farmName=this.value('Exploitation');
    const farm=this.farms.farms().find(f=>f.name===farmName);
    const plots=this.records.plots().filter(p=>!farm||((p.farmId??'atlas')===farm.id)).map(p=>p.code);
    return {...super.options,
      Exploitation:[...this.farms.farms().map(f=>f.name),'Toutes'],
      Parcelle:['Toutes',...new Set([...rows.map(row=>row[2]),...plots])],
      Culture:['Toutes',...new Set(rows.map(row=>row[3]))]};
  }
  private farmRowsForFilters(){
    const farm=this.value('Exploitation');
    const rows=this.demo.interventionRows(this.screen.panels[0].rows??[]);
    if(farm==='Toutes')return rows;
    const id=this.farms.farms().find(f=>f.name===farm)?.id;
    return rows.filter(row=>(this.records.plots().find(p=>p.code===row[2])?.farmId??'atlas')===(id??'atlas'));
  }
  override value(field:string):string{
    if(field==='Exploitation')return this.filters[field]??this.farms.farms().find(f=>f.id==='atlas')?.name??'Toutes';
    if(field==='Période')return this.filters[field]??'Toutes';
    return super.value(field);
  }
  override supportsSelection(panel:Panel):boolean{
    if(this.page.slug==='interventions')return true;
    return super.supportsSelection(panel);
  }
  override selectRow(panel:Panel, row:string[]):void {
    super.selectRow(panel, row);
    if(panel===this.screen.panels[0]) this.interventionSelected.emit(row);
  }
  override changeFilter(field:string,value:string){
    super.changeFilter(field,value);
    if(field==='Exploitation'){
      for(const key of ['Parcelle','Culture'])if(!this.options[key].includes(this.value(key)))this.filters[key]='Toutes';
    }
  }
  private iso(date:string){
    if(/^\d{4}-\d{2}-\d{2}$/.test(date))return date;
    const match=/^(\d{1,2}) (oct|nov)\.? (\d{4})$/.exec(date);
    return match?match[3]+'-'+(match[2]==='oct'?'10':'11')+'-'+match[1].padStart(2,'0'):'';
  }
  override rowsFor(panel:Panel){
    if(panel!==this.screen.panels[0])return super.rowsFor(panel);
    const period=this.value('Période');
    const ranges:Record<string,string[]>={'7 derniers jours':['2026-11-09','2026-11-15'],
      '01 oct. 2026 – 15 nov. 2026':['2026-10-01','2026-11-15'],'Octobre 2026':['2026-10-01','2026-10-31'],
      'Novembre 2026':['2026-11-01','2026-11-30'],'Période personnalisée':[this.rangeStart(),this.rangeEnd()]};
    const [start,end]=ranges[period]??['',''];
    return this.farmRowsForFilters().filter(row=>{
      const date=this.iso(row[0]);
      return (!start||date>=start)&&(!end||date<=end)&&
        ['Toutes',row[1]].includes(this.tab())&&['Toutes',row[2]].includes(this.value('Parcelle'))&&['Toutes',row[3]].includes(this.value('Culture'));
    });
  }
  get detailPanel():Panel{
    const rows=this.rowsFor(this.screen.panels[0]);
    const selected=rows.find(r=>r===this.activeRow())??rows[0];
    const original=this.screen.panels[1];
    const facts=selected===this.screen.panels[0].rows?.[0]?original.rows:
      selected?this.screen.panels[0].headers?.map((label,i)=>[label,selected[i]]):[['Aucun résultat pour ces filtres.','']];
    return {...original,rows:facts,links:selected?.[2]==='P-02'?original.links:[]};
  }
  get timelinePanel():Panel{
    const rows=this.rowsFor(this.screen.panels[0]);
    const parcel=this.value('Parcelle');
    const target=this.activeRow()?.[2]??(parcel!=='Toutes'?parcel:'');
    const timeline=target?rows.filter(r=>r[2]===target):rows;
    return {...this.screen.panels[2],title:target?`Chronologie des interventions (${target})`:'Chronologie des interventions',rows:timeline.map(r=>[r[0],r[1]])};
  }
  override factsFor(panel:Panel){return panel.rows??[];}
  override save(){
    if(this.modal()!=='Nouvelle intervention'){super.save();return;}
    const plot=this.records.plots().find(p=>p.code===this.form.plot);
    if(!plot)return;
    this.demo.add('interventions',[this.form.date,'Irrigation',plot.code,plot.crop,this.form.label,'Planifiée']);
    this.workspace.record('Intervention ajoutée : '+this.form.label+' · '+plot.code);
    this.modal.set('');this.form.label='';this.status.set('Enregistrement ajouté aux données de démonstration.');
  }
}
