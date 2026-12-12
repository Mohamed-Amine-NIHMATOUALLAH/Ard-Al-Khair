import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DashboardLanguage } from './dashboard-language';
import { AccessRole, AccessStatus } from './access-service';
import { AdditionalPage } from './additional-pages';
import { AccountDemo, RoleWorkspaceDemo, matchesWorkspaceQuery } from './role-workspace-demo';
import { roleText } from './role-workspace-language';
import { StandardSelectDirective } from './standard-select.directive';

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
  readonly demo = inject(RoleWorkspaceDemo);
  readonly page = this.route.snapshot.data['page'] as AdditionalPage;
  readonly art = 'assets/images/dashboard/';
  readonly query = signal('');
  readonly filter = signal('');
  readonly sort = signal('reference');
  readonly message = signal('');
  readonly invalid = signal(false);
  readonly statuses: AccessStatus[] = ['ACTIF','EN_ATTENTE','BLOQUE','DESACTIVE'];
  readonly roles: {role: AccessRole; summary: string}[] = [
    {role:'AGRICULTEUR',summary:'Suivi des exploitations, des parcelles et des capteurs'},
    {role:'CONSEILLER_AGRICOLE',summary:'Avis sur les analyses et décisions d’irrigation'},
    {role:'ADMINISTRATEUR',summary:'Gestion des comptes et consultation des permissions'}
  ];
  t(key: string) { return roleText(this.locale, key); }

  get detail() { return this.demo.accounts().find(item => item.id === this.route.snapshot.paramMap.get('id')); }
  get pending() { return this.demo.accounts().filter(item => item.state === 'EN_ATTENTE'); }
  get visible() {
    const rows = this.page.kind === 'account-validations' ? this.pending : this.demo.accounts();
    const by = this.sort();
    return rows.filter(row => (!this.filter() || row.state === this.filter()) &&
      matchesWorkspaceQuery(this.query(), [row.name,this.t(row.name),row.id,row.role,this.t(row.role)]))
      .sort((left,right) => (by === 'name' ? this.t(left.name).localeCompare(this.t(right.name),this.locale.selected()) :
        by === 'status' ? this.t(left.state).localeCompare(this.t(right.state),this.locale.selected()) :
        left.id.localeCompare(right.id)) || left.id.localeCompare(right.id));
  }
  history(id: string) { return this.demo.accountChanges().filter(row => row.id === id); }
  date(value: string) { return new Intl.DateTimeFormat(this.locale.selected(),{dateStyle:'short',timeStyle:'short'}).format(new Date(value)); }
  countState(state: AccessStatus) { return this.demo.accounts().filter(item => item.state === state).length; }
  countRole(role: AccessRole) { return this.demo.accounts().filter(item => item.role === role).length; }
  get kpis() {
    return [
      {label:'Total des comptes', value:this.demo.accounts().length, icon:'farm', path:'/administration/comptes'},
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

  save(event: Event, account: AccountDemo, state: string, reason: string) {
    event.preventDefault();
    this.message.set('');
    this.invalid.set(!reason.trim());
    if (this.invalid() || !this.availableStatuses(account.state).includes(state as AccessStatus)) return;
    this.demo.changeAccount(account.id,state as AccessStatus,reason.trim());
    this.message.set('Simulation enregistrée pour cette session.');
  }
}
