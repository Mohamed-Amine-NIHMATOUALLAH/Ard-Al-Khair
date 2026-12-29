import { Injectable, signal } from '@angular/core';

@Injectable({providedIn:'root'})
export class DemoState {
  readonly additions = signal<Record<string,string[][]>>({});
  readonly modifiedNames = signal<Record<string,string>>({});
  readonly archived = signal<Record<string,boolean>>({});
  readonly removedInterventions = signal<string[]>([]);

  add(screen: string, row: string[]): void {
    this.additions.update(current=>({...current,[screen]:[row,...(current[screen] ?? [])]}));
  }

  interventionRows(rows: string[][]): string[][] {
    const removed=new Set(this.removedInterventions());
    return [...(this.additions()['interventions']??[]),...rows].filter(row=>!removed.has(JSON.stringify(row)));
  }

  removeIntervention(row: string[]): void {
    const key=JSON.stringify(row);
    this.removedInterventions.update(keys=>keys.includes(key)?keys:[...keys,key]);
  }

  replaceIntervention(before:string[], after:string[]): void {
    this.removeIntervention(before);
    this.add('interventions',after);
  }

  rename(screen: string, name: string): void {
    this.modifiedNames.update(current=>({...current,[screen]:name}));
  }

  archive(screen: string): void {
    this.archived.update(current=>({...current,[screen]:true}));
  }
}
