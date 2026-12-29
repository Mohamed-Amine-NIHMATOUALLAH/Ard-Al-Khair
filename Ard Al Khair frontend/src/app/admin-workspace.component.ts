import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DashboardLanguage } from './dashboard-language';
import { AccessRole, AccessStatus, AccessService } from './access-service';
import { AdditionalPage } from './additional-pages';
import { AccountDemo, matchesWorkspaceQuery } from './role-workspace-demo';
import { roleText } from './role-workspace-language';
import { StandardSelectDirective } from './standard-select.directive';
import { OidcAuthService } from './oidc-auth.service';

@Component({
  selector: 'app-admin-workspace',
  standalone: true,
  imports: [RouterLink, StandardSelectDirective],
  templateUrl: './admin-workspace.component.html',
  styleUrls: ['./pages/tableau-de-bord/tableau-de-bord.component.scss', './role-workspace.scss', './admin-workspace.component.scss']
})
export class AdminWorkspaceComponent {
  private readonly route = inject(ActivatedRoute);
  readonly locale = inject(DashboardLanguage);
  private readonly api = inject(AccessService);
  readonly auth = inject(OidcAuthService);
  readonly accounts = signal<AccountDemo[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly page = this.route.snapshot.data['page'] as AdditionalPage;
  readonly art = 'assets/images/dashboard/';
  readonly query = signal('');
  readonly filter = signal('');
  readonly sort = signal('reference');
  readonly message = signal('');
  readonly invalid = signal(false);
  readonly saving = signal(false);
  readonly roleSelection = signal<AccessRole | null>(null);
  readonly statuses: AccessStatus[] = ['ACTIF','EN_ATTENTE','BLOQUE','DESACTIVE'];
  readonly roles: {role: AccessRole; summary: string}[] = [
    {role:'AGRICULTEUR',summary:'Suivi des exploitations, des parcelles et des capteurs'},
    {role:'CONSEILLER_AGRICOLE',summary:'Avis sur les analyses et décisions d’irrigation'},
    {role:'ADMINISTRATEUR',summary:'Gestion des comptes et consultation des permissions'}
  ];
  constructor() { this.reload(); }
  stepUp() { void this.auth.login(undefined, '/administration', 'auth', undefined, 'ard-admin-mfa'); }
  reload() {
    this.loading.set(true);
    this.error.set('');
    this.roleSelection.set(null);
    this.api.list(0, 100).subscribe({
      next: page => {
        this.accounts.set(page.comptes.map(row => ({
          id: row.id, name: [row.prenom, row.nom].filter(Boolean).join(' ') || row.id,
          role: row.role, state: row.statut,
        })));
        this.loading.set(false);
      },
      error: error => { this.error.set(error.message); this.loading.set(false); },
    });
  }
  t(key: string) { return roleText(this.locale, key); }

  get detail() { return this.accounts().find(item => item.id === this.route.snapshot.paramMap.get('id')); }
  get pending() { return this.accounts().filter(item => item.state === 'EN_ATTENTE'); }
  get visible() {
    const rows = this.page.kind === 'account-validations' ? this.pending : this.accounts();
    const by = this.sort();
    return rows.filter(row => (!this.filter() || row.state === this.filter()) &&
      matchesWorkspaceQuery(this.query(), [row.name,this.t(row.name),row.id,row.role,this.t(row.role)]))
      .sort((left,right) => (by === 'name' ? this.t(left.name).localeCompare(this.t(right.name),this.locale.selected()) :
        by === 'status' ? this.t(left.state).localeCompare(this.t(right.state),this.locale.selected()) :
        left.id.localeCompare(right.id)) || left.id.localeCompare(right.id));
  }
  date(value: string) { return new Intl.DateTimeFormat(this.locale.selected(),{dateStyle:'short',timeStyle:'short'}).format(new Date(value)); }
  countState(state: AccessStatus) { return this.accounts().filter(item => item.state === state).length; }
  countRole(role: AccessRole) { return this.accounts().filter(item => item.role === role).length; }
  get kpis() {
    return [
      {label:'Total des comptes', value:this.accounts().length, icon:'farm', path:'/administration/comptes'},
      {label:'Comptes actifs', value:this.countState('ACTIF'), icon:'plant', path:'/administration/comptes'},
      {label:'Comptes en attente', value:this.countState('EN_ATTENTE'), icon:'field', path:'/administration/validations'},
      {label:'Bloqués ou désactivés', value:this.countState('BLOQUE')+this.countState('DESACTIVE'), icon:'area', path:'/administration/comptes'}
    ];
  }

  availableStatuses(state: AccessStatus): AccessStatus[] {
    switch (state) {
      case 'EN_ATTENTE': return ['ACTIF'];
      case 'ACTIF': return ['BLOQUE','DESACTIVE'];
      case 'BLOQUE':
      case 'DESACTIVE': return ['ACTIF'];
    }
  }

  save(event: Event, account: AccountDemo, state: string) {
    event.preventDefault();
    this.message.set('');
    if (!this.availableStatuses(account.state).includes(state as AccessStatus)) return;
    const action = state === 'BLOQUE' ? 'block' : state === 'DESACTIVE' ? 'disable'
      : account.state === 'EN_ATTENTE' ? 'activate' : account.state === 'BLOQUE' ? 'unblock' : 'reactivate';
    this.api.transition(account.id, action).subscribe({
      next: () => { this.message.set('Statut enregistré.'); this.reload(); },
      error: error => this.error.set(error.message),
    });
  }

  create(event: Event, email: string, nom: string, prenom: string, role: string) {
    event.preventDefault();
    if (this.saving() || !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email) ||
        !['CONSEILLER_AGRICOLE', 'ADMINISTRATEUR'].includes(role)) {
      this.error.set('Vérifiez l’adresse e-mail et le rôle.');
      return;
    }
    this.saving.set(true);
    this.error.set('');
    const request = {email: email.trim(), nom: nom.trim(), prenom: prenom.trim()};
    const call = role === 'CONSEILLER_AGRICOLE' ? this.api.createAdvisor(request) : this.api.createAdministrator(request);
    call.subscribe({
      next: () => { this.saving.set(false); this.message.set('Compte créé dans Keycloak.'); this.reload(); },
      error: error => { this.saving.set(false); this.error.set(error.message || 'Création impossible.'); },
    });
  }

  changeRole(account: AccountDemo, role: AccessRole) {
    if (role === account.role || this.saving()) return;
    this.saving.set(true);
    this.api.assignRole(account.id, role).subscribe({
      next: () => { this.saving.set(false); this.message.set('Rôle enregistré dans Keycloak.'); this.reload(); },
      error: error => { this.saving.set(false); this.error.set(error.message || 'Modification impossible.'); },
    });
  }
}
