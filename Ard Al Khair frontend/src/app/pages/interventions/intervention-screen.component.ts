import { StandardSelectDirective } from '../../standard-select.directive';
import { Component, inject } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { LocalizePipe } from '../../localize.pipe';
import { IconComponent } from '../../icon.component';
import { ScreenComponent } from '../../screen/screen.component';
import { SeriesChartComponent } from '../../screen/series-chart.component';
import { Panel } from '../../screen/model';
import { AtlasRecords } from '../ferme/atlas-data';
import { FarmDirectory } from '../exploitations/farm-data';

@Component({
  selector:'app-screen[interventionFilters]', standalone:true,
  imports:[StandardSelectDirective,NgTemplateOutlet,FormsModule,LocalizePipe,IconComponent,RouterLink,SeriesChartComponent],
  templateUrl:'../../screen/screen.component.html',
  styleUrls:['../../screen/screen.component.scss','./intervention-controls.scss']
})
export class InterventionScreenComponent extends ScreenComponent {
  private readonly farms=inject(FarmDirectory);
  private readonly records=inject(AtlasRecords);
  override get options():Record<string,string[]>{
    const rows=this.farmRowsForFilters();
    return {...super.options,
      Exploitation:[...this.farms.farms().map(f=>f.name),'Toutes'],
      Parcelle:['Toutes',...new Set([...rows.map(row=>row[2]),...(this.value('Exploitation')==='Toutes'||this.value('Exploitation')===this.farms.farms().find(f=>f.id==='atlas')?.name?this.records.plots().map(p=>p.code):[])])],
      Culture:['Toutes',...new Set(rows.map(row=>row[3]))]};
  }
  private farmRowsForFilters(){
    const farm=this.value('Exploitation');
    return ['Toutes',this.farms.farms().find(f=>f.id==='atlas')?.name].includes(farm)
      ? [...(this.demo.additions()['interventions']??[]),...(this.screen.panels[0].rows??[])] : [];
  }
  override value(field:string):string{
    if(field==='Exploitation')return this.filters[field]??this.farms.farms().find(f=>f.id==='atlas')?.name??'Toutes';
    if(field==='Période')return this.filters[field]??'Toutes';
    return super.value(field);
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
    return {...this.screen.panels[2],rows:rows.filter(r=>r[2]==='P-02').map(r=>[r[0],r[1]])};
  }
  override factsFor(panel:Panel){return panel.rows??[];}
  override save(){
    if(this.modal()!=='Nouvelle intervention'){super.save();return;}
    const plot=this.records.plots().find(p=>p.code===this.form.plot);
    if(!plot)return;
    this.demo.add('interventions',[this.form.date,'Irrigation',plot.code,plot.crop,this.form.label,'Planifiée']);
    this.modal.set('');this.form.label='';this.status.set('Enregistrement ajouté aux données de démonstration.');
  }
}
