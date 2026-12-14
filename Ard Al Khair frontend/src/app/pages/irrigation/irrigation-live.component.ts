import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, OnDestroy, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, forkJoin, timer } from 'rxjs';
import { IrrigationApiService, IrrigationCalculation, IrrigationContext, IrrigationInput, IrrigationOperation, IrrigationResult } from '../../irrigation-api.service';
import { IrrigationRecordsComponent } from './irrigation-records.component';
import { LocalizePipe } from '../../localize.pipe';
import { Parcel, ParcelApiService } from '../../parcel-api.service';

@Component({
  selector: 'app-irrigation-live',
  imports: [DatePipe, DecimalPipe, LocalizePipe, IrrigationRecordsComponent],
  templateUrl: './irrigation-live.component.html',
  styleUrl: './irrigation-live.component.scss',
})
export class IrrigationLiveComponent implements OnDestroy {
  private readonly api = inject(IrrigationApiService);
  private readonly parcelsApi = inject(ParcelApiService);
  private readonly destroy = inject(DestroyRef);
  private historyRequest?: Subscription;
  private refreshTimer?: Subscription;
  private draft: {payload: object; context: IrrigationContext; key: string} | null = null;
  private submittedTask: string | null = null;
  private fileVersion = 0;

  readonly view = input<'recommendation' | 'forecast' | 'planning' | 'recalculation' | 'history'>('recommendation');
  readonly comparison = signal(false);
  readonly operation = computed<IrrigationOperation | undefined>(() => {
    switch (this.view()) {
      case 'recommendation': return 'RECOMMENDATION';
      case 'forecast': return 'FORECAST';
      case 'planning': return 'SCHEDULE';
      case 'recalculation': return this.comparison() ? 'SCENARIOS' : 'RECALCULATE';
      case 'history': return undefined;
    }
  });
  readonly title = computed(() => ({
    recommendation: 'Irrigation intelligente', forecast: 'Prévisions d’irrigation',
    planning: 'Planification des irrigations', recalculation: 'Recalcul des recommandations',
    history: 'Historique des irrigations',
  })[this.view()]);
  readonly recordsMode = computed(() => {
    const view = this.view();
    return view === 'planning' || view === 'recalculation' || view === 'history' ? view : null;
  });
  readonly scenarios = computed(() => Object.entries(this.selected()?.result?.scenario_comparison?.scenarios ?? {}));
  readonly forecast = computed(() => {
    const rows = this.selected()?.result?.soil_moisture_forecast;
    return Array.isArray(rows) ? rows : [];
  });
  readonly historicalMoisture = computed(() =>
    this.selected()?.result?.soil_moisture_history?.filter(row =>
      Number.isFinite(row.soil_moisture_rootzone_m3_m3)) ?? []);
  readonly moisturePlot = computed(() => {
    const series = this.historicalMoisture();
    if (series.length < 2) return '';
    const values = series.map(row => row.soil_moisture_rootzone_m3_m3);
    const min = Math.min(...values);
    const range = Math.max(...values) - min || 1;
    return values.map((value, index) =>
      `${8 + 284 * index / (values.length - 1)},${88 - 76 * (value - min) / range}`).join(' ');
  });

  readonly parcels = signal<Parcel[]>([]);
  readonly parcelId = signal('');
  readonly parcelsLoading = signal(false);
  readonly historyLoading = signal(false);
  readonly reading = signal(false);
  readonly submitting = signal(false);
  readonly waiting = signal(false);
  readonly fileName = signal('');
  readonly parcelError = signal('');
  readonly historyError = signal('');
  readonly formError = signal('');
  readonly rows = signal<IrrigationCalculation[]>([]);
  readonly selected = signal<IrrigationCalculation | null>(null);
  readonly page = signal(0);
  readonly totalPages = signal(0);

  constructor() { this.loadParcels(); }

  ngOnDestroy() { this.refreshTimer?.unsubscribe(); }

  loadParcels() {
    this.parcelsLoading.set(true);
    this.parcelError.set('');
    this.parcelsApi.list().pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: parcels => {
        this.parcels.set(parcels);
        this.parcelsLoading.set(false);
        this.chooseParcel(parcels[0]?.id ?? '');
      },
      error: error => {
        this.parcelError.set(this.errorMessage(error));
        this.parcelsLoading.set(false);
      },
    });
  }

  chooseParcel(id: string) {
    this.parcelId.set(id);
    this.historyLoading.set(false);
    this.fileVersion++;
    this.draft = null;
    this.submittedTask = null;
    this.reading.set(false);
    this.waiting.set(false);
    this.fileName.set('');
    this.formError.set('');
    this.selected.set(null);
    this.rows.set([]);
    this.page.set(0);
    this.totalPages.set(0);
    this.loadHistory(0);
  }

  async readInput(input: HTMLInputElement) {
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    const version = ++this.fileVersion;
    this.draft = null;
    this.fileName.set('');
    this.formError.set('');
    this.reading.set(true);
    try {
      const raw = JSON.parse(await file.text());
      if (version !== this.fileVersion) return;
      const operation = this.operation();
      if (!operation) return;
      let payload: object = raw;
      let context: IrrigationContext | undefined;
      if (operation === 'SCHEDULE' || operation === 'RECALCULATE') {
        context = raw?.context;
        payload = raw?.payload;
        if (!payload || Array.isArray(payload) || typeof payload !== 'object'
            || raw.payload.mode !== 'operational' || raw.payload.synthetic !== false) {
          this.formError.set('Utilisez un dossier opérationnel contenant context et payload avec synthetic à false.');
          return;
        }
      } else {
        const calculation: IrrigationInput = operation === 'SCENARIOS' ? raw?.calculation : raw;
        if (calculation?.calculation_request?.schema_version === 'a07.v1') {
          context = calculation.calculation_request.context;
        }
      }
      if (context?.mode !== 'operational'
          || typeof context.farm_id !== 'string' || !context.farm_id.trim()
          || typeof context.crop_id !== 'string' || !context.crop_id.trim()) {
        this.formError.set('Sélectionnez un dossier agronomique au format A07 en mode opérationnel.');
      } else if (context.parcel_id !== this.parcelId()) {
        this.formError.set('Ce dossier agronomique correspond à une autre parcelle.');
      } else {
        this.draft = {payload, context, key: crypto.randomUUID()};
        this.fileName.set(file.name);
      }
    } catch {
      if (version === this.fileVersion) this.formError.set('Le fichier du dossier agronomique est illisible.');
    } finally {
      if (version === this.fileVersion) this.reading.set(false);
    }
  }

  submit() {
    const operation = this.operation();
    if (!operation || !this.draft || this.submitting() || this.waiting()) return;
    this.submitting.set(true);
    this.formError.set('');
    this.api.submit(operation, this.draft.context, this.draft.payload, this.draft.key).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: request => {
        this.draft = null;
        this.fileName.set('');
        this.submitting.set(false);
        this.waiting.set(true);
        this.submittedTask = request.taskId;
        this.loadHistory(0);
      },
      error: error => {
        this.formError.set(this.errorMessage(error));
        this.submitting.set(false);
      },
    });
  }

  loadHistory(page = this.page(), background = false) {
    this.historyRequest?.unsubscribe();
    this.refreshTimer?.unsubscribe();
    if (!this.parcelId()) return;
    this.historyError.set('');
    this.historyLoading.set(!background);
    this.historyRequest = forkJoin({
      history: this.api.history(this.parcelId(), page, this.operation()),
      dashboard: this.api.dashboard(this.parcelId()),
    })
      .pipe(takeUntilDestroyed(this.destroy)).subscribe({
        next: ({history: response, dashboard}) => {
          this.page.set(page);
          this.totalPages.set(response.page?.totalPages ?? response.totalPages ?? 0);
          const rows = response.content;
          this.rows.set(rows);
          const current = rows.find(row => row.taskId === this.submittedTask)
            ?? rows.find(row => row.taskId === this.selected()?.taskId)
            ?? rows[0] ?? null;
          this.selected.set(current);
          const active = dashboard.pendingCalculations.some(row => !this.operation() || row.operation === this.operation());
          this.waiting.set(active);
          if (this.submittedTask && !this.active(current)) this.submittedTask = null;
          this.historyLoading.set(false);
          if (active) this.refreshTimer = timer(4000).subscribe(() => this.loadHistory(page, true));
        },
        error: error => {
          this.historyError.set(this.errorMessage(error));
          this.historyLoading.set(false);
          if (this.waiting() && !(error instanceof HttpErrorResponse && [401, 403, 404].includes(error.status))) {
            this.refreshTimer = timer(10000).subscribe(() => this.loadHistory(page, true));
          }
        },
      });
  }

  selectComparison(enabled: boolean) {
    this.comparison.set(enabled);
    this.chooseParcel(this.parcelId());
  }

  operationLabel(operation: IrrigationOperation) {
    return {
      FORECAST: 'Prévision', WATER_NEEDS: 'Besoins hydriques', RECOMMENDATION: 'Recommandation',
      SCHEDULE: 'Proposition de programme', RECALCULATE: 'Recalcul', SCENARIOS: 'Comparaison de scénarios',
    }[operation];
  }

  decision(result: IrrigationResult) {
    return result.recommendation ?? result.planning_proposal ?? result.recalculation ?? result.scenario_comparison;
  }

  decisionLabel(decision: string) {
    const labels: Record<string, string> = {
      NO_IRRIGATION: 'Irrigation non nécessaire', IRRIGATE_NOW: 'Irrigation à envisager maintenant',
      SCHEDULE_IRRIGATION: 'Irrigation à planifier', POSTPONE_IRRIGATION: 'Irrigation à reporter',
      INSUFFICIENT_DATA: 'Données insuffisantes', LOW_CONFIDENCE: 'Confiance insuffisante',
    };
    return labels[decision] ?? decision;
  }

  select(row: IrrigationCalculation) {
    this.submittedTask = null;
    this.selected.set(row);
  }

  status(row: IrrigationCalculation) {
    switch (row.status) {
      case 'QUEUED': return 'En attente de traitement';
      case 'PUBLISHED': return 'Calcul transmis au moteur';
      case 'FAILED': return 'Le calcul a échoué';
      case 'EXPIRED': return 'La demande de calcul a expiré';
      case 'COMPLETED': return row.scientificOutcome === 'ABSTAINED' ? 'Abstention du moteur' : 'Calcul terminé';
    }
  }

  warnings(result: IrrigationCalculation['result']) {
    return result?.warnings?.filter((value): value is string => typeof value === 'string') ?? [];
  }

  private active(row: IrrigationCalculation | null) {
    return row?.status === 'QUEUED' || row?.status === 'PUBLISHED';
  }

  private errorMessage(error: unknown) {
    if (error instanceof HttpErrorResponse) {
      switch (error.status) {
        case 401: return 'Votre session a expiré. Reconnectez-vous.';
        case 403: return 'Vous n’avez pas accès à cette ressource.';
        case 400:
        case 409:
        case 422: return 'Le service a refusé les données du dossier agronomique.';
        case 404: return 'La ressource d’irrigation est introuvable.';
      }
    }
    return 'Le service d’irrigation est indisponible. Réessayez dans quelques instants.';
  }
}
