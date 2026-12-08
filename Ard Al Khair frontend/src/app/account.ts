import { Injectable, signal, inject } from '@angular/core';
import { AccessProfile, AccessService } from './access-service';

export interface AccountProfile { name: string; roleLabel: string; photoUrl: string | null; email: string | null; phone: string | null; }

@Injectable({providedIn: 'root'})
export class Account {
  private readonly access = inject(AccessService);
  readonly notifications = signal(this.readNotifications());
  private readNotifications() {
    try { return localStorage.getItem('ard-al-khair.notifications') === 'true'; }
    catch { return false; }
  }
  setNotifications(enabled: boolean) {
    this.notifications.set(enabled);
    try { localStorage.setItem('ard-al-khair.notifications', String(enabled)); } catch { /* Session only. */ }
  }
  readonly profile = signal<AccountProfile>({name: 'Mohamed Amine', roleLabel: 'Agriculteur', photoUrl: null, email: null, phone: null});
  readonly remote = signal<AccessProfile|null>(null);
  readonly loading = signal(false);
  readonly problem = signal('');
  private receive(profile: AccessProfile) {
    this.remote.set(profile);
    this.profile.set({name:[profile.profil?.prenom,profile.profil?.nom].filter(Boolean).join(' ')||'Utilisateur',roleLabel:profile.role,phone:profile.profil?.telephone??null,email:null,photoUrl:null});
    this.loading.set(false);
  }
  loadFromBackend() {
    this.problem.set(''); this.loading.set(true); this.remote.set(null);
    this.profile.set({name:'Utilisateur',roleLabel:'',photoUrl:null,phone:null,email:null});
    this.access.me().subscribe({next:p=>this.receive(p),error:(e:Error)=>{this.problem.set(e.message);this.loading.set(false);}});
  }
  update(changes:{nom?:string;prenom?:string;telephone?:string}) {
    const current=this.remote();
    if(!current||this.loading()||!Object.keys(changes).length)return;
    this.problem.set('');this.loading.set(true);
    this.access.updateProfile({...changes,version:current.version}).subscribe({
      next:p=>this.receive(p),error:(e:Error)=>{this.problem.set(e.message);this.loading.set(false);}
    });
  }
}
