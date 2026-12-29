import { Component, ElementRef, inject, viewChild } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { InterventionScreenComponent } from './intervention-screen.component';
import { DemoState } from '../../screen/demo-state';
import { AtlasRecords } from '../ferme/atlas-data';
import { WorkspaceStateService } from '../../workspace-state.service';

@Component({
  standalone: true,
  imports: [InterventionScreenComponent, NgTemplateOutlet, FormsModule],
  templateUrl: './interventions.component.html',
  styleUrl: './interventions.component.scss'
})
export class InterventionsComponent {
  private readonly demo=inject(DemoState);
  private readonly plots=inject(AtlasRecords);
  private readonly workspace=inject(WorkspaceStateService);
  readonly dialog=viewChild<ElementRef<HTMLDialogElement>>('detailDialog');
  selected:string[]|null=null;
  editing=false;
  draft={date:'',type:'',description:'',status:''};
  readonly types=['Irrigation','Traitement','Fertilisation','Travaux culturaux'];
  readonly statuses=['Planifiée','En cours','Terminée','Annulée'];

  open(row:string[]){
    this.selected=row;this.editing=false;
    this.draft={date:row[0]??'',type:row[1]??'',description:row[4]??'',status:row[5]??''};
    this.dialog()?.nativeElement.showModal();
  }
  close(){this.dialog()?.nativeElement.close();}
  save(){
    if(!this.selected||!/^\d{4}-\d{2}-\d{2}$/.test(this.draft.date)||!this.types.includes(this.draft.type)||!this.statuses.includes(this.draft.status)||!this.draft.description.trim())return;
    const plot=this.plots.plots().find(p=>p.code===this.selected?.[2]);
    this.demo.replaceIntervention(this.selected,[this.draft.date,this.draft.type,this.selected[2],plot?.crop??this.selected[3],this.draft.description.trim(),this.draft.status]);
    this.workspace.record('Intervention modifiée : '+this.draft.type+' · '+this.selected[2]);
    this.close();this.selected=null;
  }
  remove(){if(this.selected){this.demo.removeIntervention(this.selected);this.workspace.record('Intervention supprimée : '+this.selected[1]+' · '+this.selected[2]);}this.close();this.selected=null;}
}
