import { computed, inject, Injectable, signal } from '@angular/core';
import { AccessService } from './access-service';
import { SessionContext } from './session-context';

export interface AccountProfile {
  name: string;
  roleLabel: string;
  photoUrl: string | null;
  email: string | null;
  phone: string | null;
}

const labels = {AGRICULTEUR:'Agriculteur',CONSEILLER_AGRICOLE:'Conseiller agricole',ADMINISTRATEUR:'Administrateur'};

@Injectable({providedIn:'root'})
export class Account {
  private readonly access = inject(AccessService);
  private readonly context = inject(SessionContext);
  private readonly updating = signal(false);
  private readonly updateError = signal('');
  readonly notifications = signal(this.readNotifications());
  readonly loading = computed(() => this.context.session().status === 'loading' || this.updating());
  readonly problem = computed(() => this.updateError() ||
    (this.context.session().status === 'unavailable' ? 'Le profil distant est indisponible.' : ''));
  readonly remote = computed(() => this.context.preview ? null : this.context.session().identity?.profile ?? null);
  readonly profile = computed<AccountProfile>(() => {
    const session = this.context.session();
    const details = session.identity?.profile.profil;
    return {
      name:[details?.prenom,details?.nom].filter(Boolean).join(' ') || 'Utilisateur',
      roleLabel:session.role ? labels[session.role] : '',
      photoUrl:null,email:session.identity?.profile.email ?? null,phone:details?.telephone ?? null
    };
  });

  private readNotifications() {
    try { return localStorage.getItem('ard-al-khair.notifications') === 'true'; }
    catch { return false; }
  }
  setNotifications(enabled: boolean) {
    this.notifications.set(enabled);
    if (this.context.preview) return;
    try { localStorage.setItem('ard-al-khair.notifications',String(enabled)); } catch { /* In memory. */ }
  }
  loadFromBackend() {
    this.updateError.set('');
    void this.context.verify(true);
  }
  update(changes: {nom?:string;prenom?:string;telephone?:string}) {
    const current = this.remote();
    if (!current || this.loading() || !Object.values(changes).some(value => value !== undefined)) return;
    this.updateError.set('');
    this.updating.set(true);
    this.access.updateProfile({...changes,version:current.version}).subscribe({
      next:profile => {this.context.acceptProfileDetails(profile);this.updating.set(false);},
      error:(error:Error) => {this.updateError.set(error.message);this.updating.set(false);}
    });
  }
}
