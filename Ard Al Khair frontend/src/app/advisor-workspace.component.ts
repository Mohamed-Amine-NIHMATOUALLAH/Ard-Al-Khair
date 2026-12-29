import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DashboardLanguage } from './dashboard-language';
import { AdditionalPage } from './additional-pages';
import { IconComponent } from './icon.component';
import { ReviewState, matchesWorkspaceQuery } from './role-workspace-demo';
import { DiseaseApiService, DiseasePrediction, DiseaseResult } from './disease-api.service';
import { DiseaseImageDirective } from './disease-image.directive';
import { IrrigationApiService, IrrigationCalculation, IrrigationForecast } from './irrigation-api.service';
import { ReportApiService } from './report-api.service';
import { roleText } from './role-workspace-language';
import { StandardSelectDirective } from './standard-select.directive';

@Component({
  selector: 'app-advisor-workspace',
  standalone: true,
  imports: [RouterLink, StandardSelectDirective, DiseaseImageDirective, IconComponent],
  templateUrl: './advisor-workspace.component.html',
  styleUrls: ['./pages/tableau-de-bord/tableau-de-bord.component.scss', './role-workspace.scss', './advisor-workspace.component.scss']
})
export class AdvisorWorkspaceComponent {
  private readonly route = inject(ActivatedRoute);
  readonly locale = inject(DashboardLanguage);
  private readonly diseaseApi = inject(DiseaseApiService);
  private readonly irrigationApi = inject(IrrigationApiService);
  private readonly reportApi = inject(ReportApiService);
  readonly analyses = signal<{id:string;farm:string;plot:string;prediction:string;score:string;state:ReviewState;record:DiseasePrediction}[]>([]);
  readonly irrigation = signal<{id:string;farm:string;plot:string;dose:string;soil:string;state:ReviewState;record:IrrigationCalculation}[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly page = this.route.snapshot.data['page'] as AdditionalPage;
  readonly art = 'assets/images/dashboard/';
  readonly query = signal('');
  readonly filter = signal('');
  readonly farm = signal('');
  readonly sort = signal('reference');
  readonly message = signal('');
  readonly invalid = signal(false);
  readonly reportSaving = signal(false);
  readonly reportError = signal('');
  readonly selectedAction = signal<ReviewState>('Validée');
  constructor() { this.reload(); }
  reload() {
    this.loading.set(true);
    this.error.set('');
    this.diseaseApi.history(true).subscribe({
      next: records => {
        this.analyses.set(records.map(record => {
          let result: DiseaseResult | null = null;
          try { result = typeof record.result === 'string' ? JSON.parse(record.result) : record.result; } catch { /* malformed result remains unavailable */ }
          const primary = result?.resultat_principal ?? result?.resultats_secondaires?.[0] ?? null;
          const rawScore = primary?.score ?? result?.score ?? null;
          return {
            id:record.id, farm:record.parcelName || '—', plot:record.parcelId || '—',
            prediction:primary?.maladie || 'Analyse en attente',
            score:rawScore == null ? '—' : `${Math.round(rawScore * 100)} %`,
            state:record.humanDecision === 'CONFIRMED' ? 'Validée' as ReviewState
              : record.humanDecision === 'REJECTED' ? 'Rejetée' as ReviewState : 'À examiner' as ReviewState,
            record,
          };
        }));
        this.loading.set(false);
      },
      error: error => { this.error.set(error.message || 'Service de diagnostic indisponible.'); this.loading.set(false); },
    });
    this.irrigationApi.assigned().subscribe({
      next: page => {
        const knownNames = new Map<string, string>();
        for (const a of this.analyses()) {
          if (a.record?.parcelId && a.record?.parcelName) {
            knownNames.set(a.record.parcelId, a.record.parcelName);
          }
        }
        this.irrigation.set(page.content.map(record => ({
          id: record.taskId,
          farm: knownNames.get(record.parcelId) || (record as any).parcelName || `Parcelle ${record.parcelId.slice(0, 8)}`,
          plot: record.operation,
          dose: record.result?.recommendation?.net_dose_mm == null ? 'À estimer' : `${record.result.recommendation.net_dose_mm} mm`,
          soil: record.scientificOutcome === 'ABSTAINED' ? 'Vérification terrain' : 'Voir le calcul',
          state: record.humanDecision === 'CONFIRMED' ? 'Validée' as ReviewState
            : record.humanDecision === 'REJECTED' ? 'Rejetée' as ReviewState : 'À examiner' as ReviewState,
          record,
        })));
        this.loading.set(false);
      },
      error: error => { this.error.set(error.message || 'Service d’irrigation indisponible.'); this.loading.set(false); },
    });
  }
  t(key: string) { return roleText(this.locale, key); }

  statusTone(state: ReviewState): 'success' | 'warning' | 'danger' | 'info' | 'neutral' {
    if (state === 'Validée') return 'success';
    if (state === 'Rejetée') return 'danger';
    if (state === 'À examiner' || state === 'Nouvelle photo requise' || state === 'À vérifier') return 'warning';
    return 'neutral';
  }

  get listPath() { return this.isAnalysis ? '/conseiller/analyses' : '/conseiller/irrigation'; }
  get isAnalysis() { return ['analyses','analysis-detail'].includes(this.page.kind); }
  get isList() { return ['analyses','irrigation-review'].includes(this.page.kind); }
  get rows() { return this.isAnalysis ? this.analyses() : this.irrigation(); }
  get detail() { return this.rows.find(item => item.id === this.route.snapshot.paramMap.get('id')); }
  get irrigationDetail(): IrrigationCalculation | null {
    const item = this.detail;
    return item && !('prediction' in item) ? item.record : null;
  }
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
  date(value: string) { return new Intl.DateTimeFormat(this.locale.selected(),{dateStyle:'short',timeStyle:'short'}).format(new Date(value)); }
  get kpis() {
    const analyses = this.analyses();
    const irrigation = this.irrigation();
    return [
      {label:'Analyses en attente', icon:'field', value: analyses.filter(item => item.state === 'À examiner').length, path:'/conseiller/analyses'},
      {label:'Nouvelles photos nécessaires', icon:'plant', value: analyses.filter(item => item.state === 'Nouvelle photo requise').length, path:'/conseiller/analyses'},
      {label:'Avis d’irrigation facultatifs', icon:'area', value: irrigation.filter(item => item.state === 'À examiner').length, path:'/conseiller/irrigation'},
      {label:'Validations sanitaires', icon:'farm', value: analyses.filter(item => item.state === 'Validée').length, path:'/conseiller/analyses'}
    ];
  }
  get priority() { return this.analyses().filter(item => ['À examiner','Nouvelle photo requise'].includes(item.state)); }

  get canReview() {
    const item = this.detail;
    return !!item && item.state === 'À examiner' &&
      ('prediction' in item ? item.record.canReview : item.record.status === 'COMPLETED');
  }

  irrigationForecast(record: IrrigationCalculation): IrrigationForecast[] {
    const forecast = record.result?.soil_moisture_forecast;
    return Array.isArray(forecast) ? forecast : [];
  }
  irrigationWarnings(record: IrrigationCalculation): string[] {
    return [...new Set((record.result?.warnings ?? []).filter((value): value is string =>
      typeof value === 'string' && !this.isTechnicalMessage(value)))].slice(0, 5);
  }
  visibleIrrigationExplanations(record: IrrigationCalculation): string[] {
    if (record.scientificOutcome === 'ABSTAINED' || record.status === 'FAILED') return [];
    const lines = (record.result?.recommendation ?? record.result?.planning_proposal)?.explanation_fr ?? [];
    return lines.filter((value): value is string => typeof value === 'string' && !this.isTechnicalMessage(value));
  }
  private isTechnicalMessage(message: string): boolean {
    const normalized = message.toLowerCase();
    return normalized.includes('smap')
      || normalized.includes('racinaire')
      || normalized.includes('fraîcheur')
      || normalized.includes('six heures')
      || normalized.includes('horodatage')
      || normalized.includes('moteur opérationnel')
      || normalized.includes('entrées qualifiées')
      || normalized.includes('inventée ou substituée')
      || normalized.includes('donnée météo ne respecte pas');
  }
  diseaseHypotheses(record: DiseasePrediction) {
    let result: DiseaseResult | null = null;
    try { result = typeof record.result === 'string' ? JSON.parse(record.result) : record.result; } catch { return []; }
    if (!result) return [];
    const list = [
      ...(result.resultat_principal ? [result.resultat_principal] : []),
      ...(result.resultats_secondaires ?? []),
    ];
    const seen = new Set<string>();
    return list.filter(item => {
      if (!item?.classe || seen.has(item.classe)) return false;
      seen.add(item.classe);
      return true;
    }).slice(0, 3);
  }
  formatPercent(score: number | null | undefined): string {
    return score == null || !Number.isFinite(score) ? '—' : `${(score * 100).toFixed(1)} %`;
  }
  downloadDiseaseReport(record: DiseasePrediction) {
    if (this.reportSaving()) return;
    this.reportSaving.set(true);
    this.reportError.set('');
    this.reportApi.createAndDownload('disease', {diagnosticId: record.id}).subscribe({
      next: () => this.reportSaving.set(false),
      error: error => {
        this.reportSaving.set(false);
        this.reportError.set(error.error?.detail?.trim() || error.error?.message?.trim()
          || 'Le rapport PDF du diagnostic est temporairement indisponible.');
      },
    });
  }
  downloadIrrigationReport(record: IrrigationCalculation) {
    if (!record.result || this.reportSaving()) return;
    this.reportSaving.set(true);
    this.reportError.set('');
    this.reportApi.createAndDownload('irrigation', {
      taskId: record.taskId, parcelId: record.parcelId, operation: record.operation,
      scientificOutcome: record.scientificOutcome, createdAt: record.createdAt,
      result: record.result, humanDecision: record.humanDecision, humanNote: record.humanNote,
    }).subscribe({
      next: () => this.reportSaving.set(false),
      error: () => {
        this.reportSaving.set(false);
        this.reportError.set('Le rapport PDF du calcul est temporairement indisponible.');
      },
    });
  }

  save(event: Event, id: string, reason: string) {
    event.preventDefault();
    this.message.set('');
    this.invalid.set(!reason.trim());
    if (this.invalid()) return;
    if (!this.isAnalysis) {
      const row = this.irrigation().find(item => item.id === id);
      if (!row) return;
      const confirmed = this.selectedAction() === 'Validée';
      this.irrigationApi.review(id, confirmed, reason.trim()).subscribe({
        next: () => { this.message.set('Avis d’irrigation enregistré.'); this.reload(); },
        error: error => this.error.set(error.message || 'Enregistrement impossible.'),
      });
      return;
    }
    const row = this.analyses().find(item => item.id === id);
    if (!row) return;
    const confirmed = this.selectedAction() === 'Validée';
    let result: DiseaseResult;
    try { result = typeof row.record.result === 'string' ? JSON.parse(row.record.result) : row.record.result; }
    catch { this.error.set('Résultat du diagnostic illisible.'); return; }
    const top = result.resultat_principal ?? result.resultats_secondaires?.[0];
    const classification = confirmed ? (top?.classe || '') : '';
    this.diseaseApi.confirm(id, confirmed, classification, reason.trim()).subscribe({
      next: () => { this.message.set('Avis enregistré.'); this.reload(); },
      error: error => this.error.set(error.message || 'Enregistrement impossible.'),
    });
  }
}
