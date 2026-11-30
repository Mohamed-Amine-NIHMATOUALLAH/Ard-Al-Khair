import { Injectable, signal } from '@angular/core';

@Injectable({providedIn:'root'})
export class DemoState {
  readonly additions = signal<Record<string,string[][]>>({});
  readonly modifiedNames = signal<Record<string,string>>({});
  readonly archived = signal<Record<string,boolean>>({});

  add(screen: string, row: string[]): void {
    this.additions.update(current=>({...current,[screen]:[row,...(current[screen] ?? [])]}));
  }

  rename(screen: string, name: string): void {
    this.modifiedNames.update(current=>({...current,[screen]:name}));
  }

  archive(screen: string): void {
    this.archived.update(current=>({...current,[screen]:true}));
  }
}
