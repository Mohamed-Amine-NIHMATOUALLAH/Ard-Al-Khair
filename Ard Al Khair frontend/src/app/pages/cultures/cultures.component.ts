import { StandardSelectDirective } from '../../standard-select.directive';
import { LocalizePipe } from '../../localize.pipe';
import { Component,ElementRef,computed,inject,signal,viewChild } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AtlasRecords } from '../ferme/atlas-data';
import { FarmDirectory } from '../exploitations/farm-data';
import { calendarBands,CropAssignment,CropRegister,plannedActions,species } from './crop-register';
import { CropSummaryComponent } from './crop-summary.component';

@Component({standalone:true,imports:[StandardSelectDirective,LocalizePipe,FormsModule,RouterLink,CropSummaryComponent],templateUrl:'./cultures.component.html',styleUrl:'./cultures.component.scss'})
export class CulturesComponent {
 readonly register=inject(CropRegister);
 readonly directory=inject(FarmDirectory);
 readonly records=inject(AtlasRecords);
 readonly assets='assets/images/cultures/';
 readonly actions=[{mode:'view',label:'Consulter',icon:'eye'},{mode:'edit',label:'Modifier',icon:'edit'},{mode:'delete',label:'Supprimer',icon:'delete'}] as const;
 readonly catalog=species;
 readonly bands=calendarBands;
 readonly months=['Jan','Fév','Mar','Avr','Mai','Juin','Juil','Aoû','Sep','Oct','Nov','Déc'];
 readonly month=signal(10); // November 2026, the month shown by the template
 readonly date=computed(()=>new Date(2026,this.month(),1));
 readonly states=['Saine','À surveiller','À risque'];
 readonly stages=['Croissance','Production','Développement','Floraison','Maturation','Récolte'];
 readonly filters=signal({farmId:'',plotCode:'',speciesId:'',state:''});
 private readonly params=inject(ActivatedRoute).snapshot.queryParamMap;
 ngOnInit(){
   const farmId=this.params.get('exploitation'),plotCode=this.params.get('parcelle');
   if(farmId==='atlas' && this.records.plots().some(p=>p.code===plotCode))this.filters.update(f=>({...f,farmId,plotCode:plotCode!}));
 }
 readonly fields=[{key:'farmId',label:'Exploitation',image:'farm'},{key:'plotCode',label:'Parcelle',image:'plot'},{key:'speciesId',label:'Culture',image:'crop'},{key:'state',label:'État',image:'state'}] as const;
 readonly activeRows=computed(()=>this.register.rows().filter(r=>this.directory.farms().some(f=>f.id===r.farmId)&&this.records.plots().some(p=>p.code===r.plotCode)));
 readonly visible=computed(()=>this.activeRows().filter(r=>{
  const f=this.filters();return Object.entries(f).every(([key,value])=>!value||r[key as keyof typeof f]===value)&&this.normalize(this.name(r.speciesId)).includes(this.normalize(this.register.query().trim()));
 }));
 readonly speciesShown=computed(()=>species.filter(s=>this.visible().some(r=>r.speciesId===s.id)));
 readonly summaries=computed(()=>species.filter((s,i)=>i<3||this.activeRows().some(r=>r.speciesId===s.id)));
 readonly tasks=computed(()=>plannedActions.flatMap(task=>{
  const row=this.visible().find(r=>r.id===task.assignmentId);
  return row&&this.date().getFullYear()===2026&&this.date().getMonth()===10?[{...task,row}]:[];
 }));
 readonly modal=viewChild.required<ElementRef<HTMLDialogElement>>('modal');
 readonly mode=signal<'add'|'edit'|'delete'|'view'|'phase'|'task'>('view');
 draft=this.blank();
 message='';
 note='';
 private blank():CropAssignment{return {id:'',farmId:'atlas',plotCode:'',speciesId:'',planted:'',stage:'',state:'Saine',variety:null,campaignId:null};}
 private normalize(s:string){return s.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLocaleLowerCase('fr');}
 name(id:string){return species.find(s=>s.id===id)?.name??'Indisponible';}
 farm(id:string){return this.directory.farms().find(f=>f.id===id)?.name??'Indisponible';}
 area(code:string){const plot=this.records.plots().find(p=>p.code===code);return plot?plot.hectares.toFixed(1)+' ha':'Indisponible';}
 count(id:string){return new Set(this.visible().filter(r=>r.speciesId===id).map(r=>r.plotCode)).size;}
 image(id:string,big=false){return ['wheat','olive','grapes','active'].includes(id)?this.assets+id+(big?'':'-row')+'.png':'assets/images/ferme-al-atlas/'+id+'.png';}
 dateLabel(iso:string){if(!iso)return 'Indisponible';return new Intl.DateTimeFormat('fr-FR',{day:'2-digit',month:'short',year:'numeric'}).format(new Date(iso+'T12:00:00'));}
 scopedRows(){return this.activeRows().filter(r=>!this.filters().farmId||r.farmId===this.filters().farmId);}
 options(key:keyof ReturnType<typeof this.filters>){
  if(key==='farmId')return this.directory.farms().map(f=>[f.id,f.name]);
  if(key==='plotCode')return (this.filters().farmId && this.filters().farmId!=='atlas'?[]:this.records.plots().map(p=>p.code)).map(code=>[code,code]);
  if(key==='speciesId')return [...new Set(this.scopedRows().map(r=>r.speciesId))].map(id=>[id,this.name(id)]);
  return [...new Set(this.scopedRows().map(r=>r.state))].map(s=>[s,s]);
 }
 filter(key:keyof ReturnType<typeof this.filters>,value:string){this.filters.update(f=>({...f,...(key==='farmId'?{plotCode:'',speciesId:'',state:''}:{}),[key]:value}));}
 reset(){this.filters.set({farmId:'',plotCode:'',speciesId:'',state:''});this.register.query.set('');}
 shift(n:number){this.month.update(m=>m+n);}
 open(mode:ReturnType<typeof this.mode>,record?:CropAssignment,note=''){
  this.mode.set(mode);this.draft=record?{...record}:{...this.blank(),plotCode:this.filters().plotCode};this.message='';this.note=note;this.modal().nativeElement.showModal();
 }
 phase(speciesId:string,label:string){this.open('phase',this.visible().find(r=>r.speciesId===speciesId),label);}
 close(){this.modal().nativeElement.close();}
 choosePlot(code:string){this.draft.plotCode=code;const plot=this.records.plots().find(p=>p.code===code);this.draft.speciesId=species.find(s=>s.name===plot?.crop)?.id??'';}
 save(){
  if(this.mode()==='delete'){this.register.remove(this.draft.id);this.close();return;}
  const r=this.draft;
  if(!this.directory.farms().some(f=>f.id===r.farmId)||r.farmId!=='atlas'||!this.records.plots().some(p=>p.code===r.plotCode)||!species.some(s=>s.id===r.speciesId)||!r.planted||Number.isNaN(Date.parse(r.planted))||!this.stages.includes(r.stage)||!this.states.includes(r.state)){this.message='Renseignez la parcelle, la culture, la date, le stade et l’état.';return;}
  if(this.register.rows().some(other=>other.id!==r.id&&other.farmId===r.farmId&&other.plotCode===r.plotCode)){this.message='Cette parcelle possède déjà une affectation active.';return;}
  const plot=this.records.plots().find(p=>p.code===r.plotCode)!;
  if(plot.crop==='Indisponible'){
    this.records.plots.update(rows=>rows.map(p=>p.code===plot.code?{...p,crop:this.name(r.speciesId),icon:r.speciesId}:p));
  }else if(plot.crop!==this.name(r.speciesId)){this.message='La culture doit correspondre à la culture actuelle de la parcelle.';return;}

  this.register.save({...r,id:r.id||crypto.randomUUID(),variety:r.variety?.trim()||null});this.close();
 }
}
