import { AfterViewInit, Component, ElementRef, inject, signal, input, output, viewChild, OnInit } from '@angular/core';
import { AccessService } from './access-service';
import { OidcAuthService } from './oidc-auth.service';
import { Account } from './account';
import { DashboardLanguage, languages, Language } from './dashboard-language';
import { SessionContext } from './session-context';
import { UserProfileService } from './core/user-profile.service';

export const accountActions = [
  {key: 'profile', label: 'Mon profil', icon: 'User'},
  {key: 'settings', label: 'Paramètres du compte', icon: 'Settings'},
  {key: 'security', label: 'Sécurité du compte', icon: 'Shield'},
  {key: 'logout', label: 'Se déconnecter', icon: 'LogOut'}
] as const;
export type AccountPanel = typeof accountActions[number]['key'];

@Component({
  selector: 'app-personal-account',
  standalone: true,
  templateUrl: './personal-account.component.html',
  styleUrl: './personal-account.component.scss'
})
export class PersonalAccountComponent implements AfterViewInit, OnInit {
  readonly panel = input.required<AccountPanel>();
  readonly avatar = input.required<string>();
  readonly closed = output<void>();
  readonly modal = viewChild.required<ElementRef<HTMLDialogElement>>('modal');
  readonly account = inject(Account);
  readonly locale = inject(DashboardLanguage);
  readonly auth=inject(OidcAuthService);
  readonly session=inject(SessionContext);
  
  // Nouveau: service pour charger le profil réel
  private readonly userProfile = inject(UserProfileService);
  readonly profile = this.userProfile.profile;

  ngOnInit() {
    // Charger le profil utilisateur depuis le backend
    this.loadUserProfile();
  }

  private loadUserProfile() {
    this.userProfile.getProfile().subscribe({
      error: (err) => console.warn('Impossible de charger le profil depuis le backend:', err)
    });
  }
  readonly languages = languages;
  get title() { return this.locale.text(accountActions.find(a => a.key === this.panel())!.label); }
  private readonly access=inject(AccessService);
  readonly sessions=signal<string[]>([]);
  readonly sessionError=signal('');
  readonly pending=signal<string|null>(null);
  readonly busy=signal(false);
  ngAfterViewInit() {
    this.modal().nativeElement.showModal();
    if(this.auth.authenticated && this.panel()==='security')this.loadSessions();
  }
  loadSessions(){
    this.busy.set(true);this.sessionError.set('');
    this.access.sessions().subscribe({next:ids=>{this.sessions.set(ids);this.busy.set(false);},
      error:(e:Error)=>{this.sessionError.set(e.message);this.busy.set(false);}});
  }
  revoke(id:string){
    if(this.busy()||this.pending()!==id)return;
    this.busy.set(true);
    this.access.revokeSession(id).subscribe({next:()=>{this.pending.set(null);this.loadSessions();},
      error:(e:Error)=>{this.sessionError.set(e.message);this.busy.set(false);}});
  }
  changeLanguage(event: Event) {
    const value = (event.target as HTMLSelectElement).value as Language;
    if (languages.some(l => l.code === value)) this.locale.select(value);
  }
}
