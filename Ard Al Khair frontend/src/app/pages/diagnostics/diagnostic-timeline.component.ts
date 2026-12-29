import { DatePipe } from '@angular/common';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Subscription, finalize } from 'rxjs';
import { DiagnosticParcel, DiseaseApiService } from '../../disease-api.service';
import { HistoryApiService, HistoryEvent, HistoryPage } from '../../history-api.service';
import { IconComponent } from '../../icon.component';
import { OidcAuthService } from '../../oidc-auth.service';
import { ReportApiService } from '../../report-api.service';

const labels: Record<string, string> = {
  DISEASE_PREDICTION: 'Diagnostic IA terminé',
  DISEASE_DETECTED: 'Maladie détectée',
  DISEASE_ABSTENTION: 'Abstention du modèle',
  DISEASE_REVIEW_REQUIRED: 'Validation humaine requise',
  DISEASE_HUMAN_CONFIRMATION: 'Décision du conseiller',
  DISEASE_CONFIRMED: 'Diagnostic confirmé',
  DISEASE_REJECTED: 'Diagnostic rejeté',
  DISEASE_ANALYSIS_FAILED: 'Analyse échouée',
  REPORT_GENERATED: 'Rapport PDF généré',
  REPORT_DOWNLOADED: 'Rapport PDF téléchargé'
};

@Component({
  selector: 'app-diagnostic-timeline',
  imports: [DatePipe, FormsModule, IconComponent, RouterLink],
  templateUrl: './diagnostic-timeline.component.html',
  styleUrl: './diagnostic-timeline.component.scss'
})
export class DiagnosticTimelineComponent {
  private readonly api = inject(HistoryApiService);
  private readonly disease = inject(DiseaseApiService);
  private readonly reports = inject(ReportApiService);
  private readonly destroy = inject(DestroyRef);
  readonly auth = inject(OidcAuthService);
  readonly page = signal<HistoryPage | null>(null);
  readonly parcels = signal<DiagnosticParcel[]>([]);
  readonly selected = signal<HistoryEvent | null>(null);
  readonly error = signal('');
  readonly loading = signal(false);
  readonly downloading = signal(false);
  readonly eventTypes = Object.entries(labels);
  filters = {search:'', parcelId:'', eventType:'', from:'', to:''};
  private activeFilters = {...this.filters};
  private request?: Subscription;
  private detailRequest?: Subscription;

  constructor() {
    if (!this.auth.authenticated) return;
    this.disease.parcels().pipe(takeUntilDestroyed()).subscribe({
      next: parcels => this.parcels.set(parcels),
      error: () => this.parcels.set([])
    });
    this.load(0);
  }

  applyFilters(): void {
    this.activeFilters = {...this.filters};
    this.load(0);
  }

  load(index: number): void {
    if (index < 0) return;
    this.request?.unsubscribe();
    this.detailRequest?.unsubscribe();
    this.selected.set(null);
    this.error.set('');
    this.loading.set(true);
    const filters = this.activeFilters;
    this.request = this.api.list({
      search: filters.search.trim(), eventType: filters.eventType, parcelId: filters.parcelId,
      from: filters.from ? new Date(filters.from + 'T00:00:00').toISOString() : undefined,
      to: filters.to ? new Date(filters.to + 'T23:59:59.999').toISOString() : undefined,
      diagnosticOnly: true, page: index, size: 10
    }).pipe(takeUntilDestroyed(this.destroy), finalize(() => this.loading.set(false))).subscribe({
      next: page => this.page.set(page),
      error: error => {
        this.page.set(null);
        this.error.set(this.requestError(error, 'Impossible de charger la chronologie.'));
      }
    });
  }

  open(item: HistoryEvent): void {
    this.detailRequest?.unsubscribe();
    this.error.set('');
    this.selected.set(null);
    this.detailRequest = this.api.detail(item.id).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: value => this.selected.set(value),
      error: error => this.error.set(this.requestError(error, 'Impossible de consulter cette activité.'))
    });
  }

  label(event: HistoryEvent): string {
    return labels[event.eventType] ?? 'Activité de diagnostic';
  }

  data(event: HistoryEvent): {parcelName?: string; disease?: string; reportType?: string} {
    try { return JSON.parse(event.payloadJson ?? '{}') ?? {}; } catch { return {}; }
  }

  parcelName(event: HistoryEvent): string {
    return this.data(event).parcelName || this.parcels().find(p => p.id === event.parcelId)?.nom || 'Parcelle non renseignée';
  }

  diagnosticId(event: HistoryEvent): string | null {
    return event.eventType.startsWith('DISEASE_') && event.eventType !== 'DISEASE_ANALYSIS_FAILED'
      ? event.aggregateId ?? null : null;
  }

  reportId(event: HistoryEvent): string | null {
    return event.eventType.startsWith('REPORT_') ? event.aggregateId ?? null : null;
  }

  download(id: string): void {
    if (this.downloading()) return;
    this.downloading.set(true);
    this.reports.download({id, fileName:'rapport-diagnostic.pdf'})
      .pipe(takeUntilDestroyed(this.destroy), finalize(() => this.downloading.set(false)))
      .subscribe({
        next: () => this.load(this.page()?.number ?? 0),
        error: error => this.error.set(this.requestError(error, 'Impossible de télécharger ce rapport.'))
      });
  }

  private requestError(error: {status?: number; error?: {detail?: string; message?: string}}, fallback: string): string {
    if (error.status === 401) return 'Connectez-vous pour consulter cette activité.';
    if (error.status === 404) return 'Cette activité ou ce rapport est introuvable.';
    return error.error?.detail?.trim() || error.error?.message?.trim() || fallback;
  }
}
