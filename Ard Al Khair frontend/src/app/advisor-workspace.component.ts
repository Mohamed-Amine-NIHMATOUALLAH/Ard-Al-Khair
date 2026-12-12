import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DashboardLanguage } from './dashboard-language';
import { AdditionalPage } from './additional-pages';
import { RoleWorkspaceDemo, ReviewState, matchesWorkspaceQuery } from './role-workspace-demo';
import { roleText } from './role-workspace-language';
import { StandardSelectDirective } from './standard-select.directive';

@Component({
  selector: 'app-advisor-workspace',
  standalone: true,
  imports: [RouterLink, StandardSelectDirective],
  templateUrl: './advisor-workspace.component.html',
  styleUrls: ['./pages/tableau-de-bord/tableau-de-bord.component.scss', './role-workspace.scss', './advisor-workspace.component.scss']
})
export class AdvisorWorkspaceComponent {
  private readonly route = inject(ActivatedRoute);
  readonly locale = inject(DashboardLanguage);
  readonly demo = inject(RoleWorkspaceDemo);
  readonly page = this.route.snapshot.data['page'] as AdditionalPage;
  readonly art = 'assets/images/dashboard/';
  readonly query = signal('');
  readonly filter = signal('');
  readonly farm = signal('');
  readonly sort = signal('reference');
  readonly message = signal('');
  readonly invalid = signal(false);
  readonly selectedAction = signal<ReviewState>('Validée');
  t(key: string) { return roleText(this.locale, key); }

  get listPath() { return this.isAnalysis ? '/conseiller/analyses' : '/conseiller/irrigation'; }
  get isAnalysis() { return ['analyses','analysis-detail'].includes(this.page.kind); }
  get isList() { return ['analyses','irrigation-review'].includes(this.page.kind); }
  get rows() { return this.isAnalysis ? this.demo.analyses() : this.demo.irrigation(); }
  get detail() { return this.rows.find(item => item.id === this.route.snapshot.paramMap.get('id')); }
  get statuses() { return [...new Set(this.rows.map(row => row.state))]; }
  get farms() { return [...new Set(this.rows.map(row => row.farm))].sort((a,b)=>a.localeCompare(b,this.locale.selected())); }
  get visible() {
    const by = this.sort();
    return this.rows.filter(row => (!this.filter() || row.state === this.filter()) && (!this.farm() || row.farm === this.farm()) &&
      matchesWorkspaceQuery(this.query(), [row.id,row.farm,row.plot,...('prediction' in row ? [this.t(row.prediction)] : [])]))
      .sort((left,right) => (by === 'farm' ? left.farm.localeCompare(right.farm,this.locale.selected()) :
        by === 'status' ? this.t(left.state).localeCompare(this.t(right.state),this.locale.selected()) :
        left.id.localeCompare(right.id)) || left.id.localeCompare(right.id));
  }
  history(id: string) { return this.demo.reviews().filter(row => row.id === id); }
  date(value: string) { return new Intl.DateTimeFormat(this.locale.selected(),{dateStyle:'short',timeStyle:'short'}).format(new Date(value)); }
  get kpis() {
    const analyses = this.demo.analyses();
    const irrigation = this.demo.irrigation();
    return [
      {label:'Analyses en attente', icon:'field', value: analyses.filter(item => item.state === 'À examiner').length, path:'/conseiller/analyses'},
      {label:'Nouvelles photos nécessaires', icon:'plant', value: analyses.filter(item => item.state === 'Nouvelle photo requise').length, path:'/conseiller/analyses'},
      {label:'Avis d’irrigation facultatifs', icon:'area', value: irrigation.filter(item => item.state === 'Avis facultatif').length, path:'/conseiller/irrigation'},
      {label:'Validations sanitaires', icon:'farm', value: analyses.filter(item => item.state === 'Validée').length, path:'/conseiller/analyses'}
    ];
  }
  get priority() { return this.demo.analyses().filter(item => ['À examiner','Nouvelle photo requise'].includes(item.state)); }

  get canReview() {
    const item = this.detail;
    return !!item && (this.isAnalysis ? ['À examiner','À vérifier'].includes(item.state) : item.state === 'Avis facultatif');
  }

  save(event: Event, id: string, reason: string) {
    event.preventDefault();
    this.message.set('');
    this.invalid.set(!reason.trim());
    if (this.invalid()) return;
    const saved = this.isAnalysis ? this.demo.reviewAnalysis(id,this.selectedAction(),reason) : this.demo.giveIrrigationOpinion(id,reason);
    this.message.set(saved ? 'Simulation enregistrée pour cette session.' : 'Action indisponible dans cet état.');
  }
}
