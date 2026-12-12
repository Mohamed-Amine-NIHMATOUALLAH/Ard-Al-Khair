import { Injectable, signal } from '@angular/core';
import { AccessRole, AccessStatus } from './access-service';

export type ReviewState = 'À examiner' | 'Nouvelle photo requise' | 'Validée' | 'Rejetée' | 'À vérifier';
type AdvisoryState = 'Avis facultatif' | 'Avis transmis';
export interface WorkspaceTrace<T> {
  sequence: number;
  id: string;
  previous: T;
  state: T;
  reason: string;
  date: string;
}
export interface AccountDemo {
  id: string;
  name: string;
  role: AccessRole;
  state: AccessStatus;
}
@Injectable({providedIn: 'root'})
export class RoleWorkspaceDemo {
  readonly analyses = signal([
    {id:'AN-024', farm:'Ferme Al Atlas', plot:'P-02', prediction:'Tache foliaire', score:'93 %', state:'À examiner' as ReviewState},
    {id:'AN-021', farm:'Oued Zem', plot:'P-01', prediction:'Données insuffisantes', score:'—', state:'Nouvelle photo requise' as ReviewState},
    {id:'AN-023', farm:'Ferme Al Atlas', plot:'P-03', prediction:'Parcelle saine', score:'88 %', state:'Validée' as ReviewState}
  ]);
  readonly irrigation = signal([
    {id:'IR-008', farm:'Ferme Al Atlas', plot:'P-02', dose:'18 mm', soil:'22 %', state:'Avis facultatif' as AdvisoryState},
    {id:'IR-006', farm:'Oued Zem', plot:'P-03', dose:'12 mm', soil:'28 %', state:'Avis facultatif' as AdvisoryState},
    {id:'IR-005', farm:'Ferme Al Atlas', plot:'P-01', dose:'15 mm', soil:'24 %', state:'Avis transmis' as AdvisoryState}
  ]);
  readonly accounts = signal<AccountDemo[]>([
    {id:'A-001', name:'Compte démo Agriculteur', role:'AGRICULTEUR', state:'ACTIF'},
    {id:'A-002', name:'Compte démo Conseiller', role:'CONSEILLER_AGRICOLE', state:'EN_ATTENTE'},
    {id:'A-003', name:'Compte démo Administration', role:'ADMINISTRATEUR', state:'ACTIF'},
    {id:'A-004', name:'Compte démo suspendu', role:'AGRICULTEUR', state:'BLOQUE'}
  ]);
  readonly reviews = signal<WorkspaceTrace<ReviewState|AdvisoryState>[]>([]);
  readonly accountChanges = signal<WorkspaceTrace<AccessStatus>[]>([]);
  private sequence = 0;

  reviewAnalysis(id: string, state: ReviewState, reason: string) {
    const row = this.analyses().find(item => item.id === id);
    if (!row || !['À examiner','À vérifier'].includes(row.state) || !reason.trim() ||
      (row.prediction === 'Données insuffisantes' && state === 'Validée')) return false;
    this.analyses.update(rows => rows.map(item => item.id === id ? {...item,state} : item));
    this.traceReview(id,row.state,state,reason);
    return true;
  }

  giveIrrigationOpinion(id: string, reason: string) {
    const row = this.irrigation().find(item => item.id === id);
    if (row?.state !== 'Avis facultatif' || !reason.trim()) return false;
    const state = 'Avis transmis';
    this.irrigation.update(rows => rows.map(item => item.id === id ? {...item,state} : item));
    this.traceReview(id,row.state,state,reason);
    return true;
  }

  private traceReview(id:string, previous:ReviewState|AdvisoryState, state:ReviewState|AdvisoryState, reason:string) {
    this.reviews.update(rows => [{
      sequence: ++this.sequence,id,previous,state,reason:reason.trim(),date:new Date().toISOString()
    }, ...rows]);
  }

  changeAccount(id: string, state: AccessStatus, reason: string) {
    const previous = this.accounts().find(row => row.id === id)?.state;
    if (!previous || previous === state) return;
    this.accounts.update(rows => rows.map(row => row.id === id ? {...row,state} : row));
    this.accountChanges.update(rows => [{
      sequence: ++this.sequence,id,previous,state,reason,date:new Date().toISOString()
    }, ...rows]);
  }
}

export function matchesWorkspaceQuery(query: string, entries: string[]) {
  const normalize = (value: string) => value.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().trim();
  const needle = normalize(query);
  return !needle || entries.some(item => normalize(item).includes(needle));
}
