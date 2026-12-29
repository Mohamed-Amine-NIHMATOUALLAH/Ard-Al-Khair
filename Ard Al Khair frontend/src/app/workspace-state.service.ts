import { effect, inject, Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Subject, catchError, concatMap, debounceTime, EMPTY } from 'rxjs';
import { Farm, FarmDirectory } from './pages/exploitations/farm-data';
import { AtlasPlot, AtlasRecords } from './pages/ferme/atlas-data';
import { CropAssignment, CropRegister } from './pages/cultures/crop-register';
import { DemoState } from './screen/demo-state';
import { OidcAuthService } from './oidc-auth.service';

interface Snapshot {
  farms: Farm[];
  plots: AtlasPlot[];
  archivedPlots: AtlasPlot[];
  crops: CropAssignment[];
  additions: Record<string,string[][]>;
  modifiedNames: Record<string,string>;
  archived: Record<string,boolean>;
  removedInterventions: string[];
  journal: WorkspaceEvent[];
}

export interface WorkspaceEvent { id:string; description:string; occurredAt:string }

@Injectable({providedIn:'root'})
export class WorkspaceStateService {
  private readonly http=inject(HttpClient);
  private readonly auth=inject(OidcAuthService);
  private readonly farms=inject(FarmDirectory);
  private readonly records=inject(AtlasRecords);
  private readonly crops=inject(CropRegister);
  private readonly demo=inject(DemoState);
  private readonly ready=signal(false);
  private readonly saves=new Subject<Snapshot>();
  private started=false;
  readonly error=signal('');
  readonly journal=signal<WorkspaceEvent[]>([]);

  record(description:string){
    this.journal.update(events=>[{id:crypto.randomUUID(),description,occurredAt:new Date().toISOString()},...events].slice(0,100));
  }

  constructor(){
    this.saves.pipe(debounceTime(350),concatMap(snapshot=>this.http.put<void>('/api/v1/parcels/workspace',snapshot).pipe(
      catchError(()=>{this.error.set('Enregistrement indisponible.');return EMPTY;})
    ))).subscribe();
    effect(()=>{
      const snapshot:Snapshot={farms:this.farms.farms(),plots:this.records.plots(),archivedPlots:this.records.archivedPlots(),
        crops:this.crops.rows(),additions:this.demo.additions(),modifiedNames:this.demo.modifiedNames(),archived:this.demo.archived(),removedInterventions:this.demo.removedInterventions(),journal:this.journal()};
      if(this.ready())this.saves.next(snapshot);
    });
  }

  load(){
    if(this.started||!this.auth.authenticated)return;
    this.started=true;
    this.http.get<Partial<Snapshot>>('/api/v1/parcels/workspace').subscribe({
      next:state=>{
        if(Array.isArray(state.farms))this.farms.restore(state.farms);
        if(Array.isArray(state.plots))this.records.plots.set(state.plots);
        if(Array.isArray(state.archivedPlots))this.records.archivedPlots.set(state.archivedPlots);
        if(Array.isArray(state.crops))this.crops.rows.set(state.crops);
        if(state.additions&&typeof state.additions==='object')this.demo.additions.set(state.additions);
        if(state.modifiedNames&&typeof state.modifiedNames==='object')this.demo.modifiedNames.set(state.modifiedNames);
        if(state.archived&&typeof state.archived==='object')this.demo.archived.set(state.archived);
        if(Array.isArray(state.removedInterventions))this.demo.removedInterventions.set(state.removedInterventions);
        if(Array.isArray(state.journal))this.journal.set(state.journal);
        this.ready.set(true);
      },
      error:()=>{this.started=false;this.error.set('Impossible de charger les données enregistrées.');}
    });
  }
}
