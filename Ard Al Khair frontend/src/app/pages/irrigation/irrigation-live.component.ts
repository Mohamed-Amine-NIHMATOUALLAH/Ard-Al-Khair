import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, OnDestroy, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { Subscription, forkJoin, timer } from 'rxjs';
import { IconComponent } from '../../icon.component';
import { IrrigationApiService, IrrigationCalculation, IrrigationOperation, IrrigationResult } from '../../irrigation-api.service';
import { IrrigationRecordsComponent } from './irrigation-records.component';
import { LocalizePipe } from '../../localize.pipe';
import { Parcel, ParcelApiService } from '../../parcel-api.service';
import { ReportApiService } from '../../report-api.service';
import {
  DemoAnalysis, DemoHistoryFilter, DemoPlanStatus, DemoPlanning,
  IrrigationDemoService,
} from '../../services/irrigation-demo.service';
import {
  IRRIGATION_AGRONOMY_REFERENCE,
} from '../../services/irrigation-agronomy-reference';
import { IrrigationEstimationService } from '../../services/irrigation-estimation.service';

@Component({
  selector: 'app-irrigation-live',
  imports: [DatePipe, DecimalPipe, RouterLink, IconComponent, LocalizePipe, IrrigationRecordsComponent],
  templateUrl: './irrigation-live.component.html',
  styleUrl: './irrigation-live.component.scss',
})
export class IrrigationLiveComponent implements OnDestroy {
  private readonly api = inject(IrrigationApiService);
  private readonly parcelsApi = inject(ParcelApiService);
  private readonly reportApi = inject(ReportApiService);
  private readonly estimation = inject(IrrigationEstimationService);
  readonly demo = inject(IrrigationDemoService);
  private readonly destroy = inject(DestroyRef);
  private historyRequest?: Subscription;
  private refreshTimer?: Subscription;
  private submittedTask: string | null = null;
  private readonly parcelSelectionKey = 'ard-irrigation-parcel';
  private readonly stateStorageKey = 'ard-irrigation-persisted-v1';

  readonly view = input<'recommendation' | 'forecast' | 'planning' | 'recalculation' | 'history'>('recommendation');
  readonly demoMode = this.demo.demoMode;
  readonly comparison = signal(false);
  readonly operation = computed<IrrigationOperation | undefined>(() => {
    switch (this.view()) {
      case 'recommendation': return 'RECOMMENDATION';
      case 'forecast': return 'FORECAST';
      case 'planning': return 'RECOMMENDATION';
      case 'recalculation': return 'RECOMMENDATION';
      case 'history': return undefined;
    }
  });
  readonly title = computed(() => ({
    recommendation: 'Irrigation intelligente', forecast: 'Prévisions d’irrigation',
    planning: 'Planification des irrigations', recalculation: 'Recalcul des recommandations',
    history: 'Historique des irrigations',
  })[this.view()]);
  readonly subtitle = computed(() => ({
    recommendation: 'Analysez les besoins en eau de vos parcelles et consultez les recommandations d’irrigation.',
    forecast: 'Anticipez l’évolution des besoins hydriques et de l’humidité du sol sur plusieurs jours.',
    planning: 'Organisez vos créneaux d’irrigation, suivez les programmes et enregistrez les exécutions.',
    recalculation: 'Simulez l’impact des paramètres culturaux et recalculez vos recommandations d’eau.',
    history: 'Consultez l’ensemble des analyses, programmes et exécutions enregistrés par parcelle.',
  })[this.view()]);
  readonly viewIcon = computed(() => ({
    recommendation: 'Droplet',
    forecast: 'Chart',
    planning: 'Calendar',
    recalculation: 'Settings',
    history: 'Table',
  })[this.view()]);
  readonly selectedParcel = computed(() => this.parcels().find(item => item.id === this.parcelId()) ?? null);
  readonly showParamEditor = signal(false);
  readonly overrideCrop = signal<string | null>(null);
  readonly overrideArea = signal<number | null>(null);
  readonly overrideKc = signal<number | null>(null);
  readonly overrideEfficiency = signal<number | null>(null);
  readonly activeParcelSummary = computed(() => {
    const parcel = this.selectedParcel();
    const demo = this.selectedDemoParcel();
    const crop = this.overrideCrop() ?? parcel?.cropType ?? demo?.crop ?? 'Tomates';
    const profile = this.estimation.profileFor(crop);
    const area = this.overrideArea() ?? parcel?.superficieHectares ?? demo?.area ?? this.estimation.scenario.areaHa;
    const baseKc = this.overrideKc() ?? parcel?.cropCoefficient ?? demo?.kc ?? profile.kc;
    const efficiency = this.overrideEfficiency() ?? parcel?.irrigationEfficiency ?? demo?.irrigationEfficiency ?? this.estimation.scenario.irrigationEfficiency;
    const stage = parcel?.growthStage ?? demo?.cropStage ?? profile.stage;
    return {
      id: parcel?.id ?? demo?.id ?? 'parcel-1',
      name: parcel?.nom ?? demo?.name ?? 'Parcelle principale',
      location: parcel?.localisation ?? 'Exploitation agricole',
      crop,
      area,
      kc: baseKc,
      efficiency,
      stage,
    };
  });
  readonly primaryActionLabel = computed(() => {
    if (this.submitting()) return 'Analyse en cours…';
    switch (this.view()) {
      case 'recalculation': return 'Recalculer';
      case 'planning': return 'Planifier l’irrigation';
      case 'forecast': return 'Calculer les besoins';
      default: return 'Analyser les besoins en eau';
    }
  });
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
  readonly submitting = signal(false);
  readonly waiting = signal(false);
  readonly parcelError = signal('');
  readonly historyError = signal('');
  readonly formError = signal('');
  readonly reportError = signal('');
  readonly reportSaving = signal(false);
  readonly advisorSaving = signal(false);
  readonly advisorMessage = signal('');
  readonly demoParcelId = this.demo.selectedParcelId;
  readonly fallbackAnalysis = signal<DemoAnalysis | null>(null);
  readonly demoAnalysis = computed(() => this.demoMode() ? this.demo.analysis() : this.fallbackAnalysis());
  readonly previousDemoAnalysis = this.demo.previousAnalysis;
  readonly demoAdjustmentPercent = this.demo.adjustmentPercent;
  readonly demoError = signal('');
  readonly demoPlanError = signal('');
  readonly demoHistoryStatus = signal<DemoPlanStatus | 'ALL'>('ALL');
  readonly demoHistoryFrom = signal('');
  readonly demoHistoryTo = signal('');
  readonly demoCalendarMonth = signal(new Date());
  readonly demoCalendarView = signal<'month' | 'week'>('month');
  readonly showDemoPlanForm = signal(false);
  readonly editingDemoPlan = signal<DemoPlanning | null>(null);
  readonly demoParcels = this.demo.parcels;
  readonly selectedDemoParcel = computed(() => this.demo.getParcel(this.demoParcelId()) ?? null);
  readonly agronomyReference = IRRIGATION_AGRONOMY_REFERENCE;
  readonly demoScenarioParameters = computed(() => {
    const parcel = this.selectedDemoParcel();
    const profile = this.estimation.profileFor(parcel?.crop ?? '');
    return {
      kc: parcel?.kc ?? profile.kc,
      stage: parcel?.cropStage ?? profile.stage,
      area: parcel?.area ?? this.estimation.scenario.areaHa,
      efficiency: parcel?.irrigationEfficiency ?? this.estimation.scenario.irrigationEfficiency,
    };
  });
  readonly suggestedPlan = computed(() => {
    const analysis = this.demoAnalysis();
    const flowRate = this.estimation.scenario.flowRateM3H;
    return {
      volume: analysis ? Math.round(analysis.totalVolume * 10) / 10 : '',
      duration: analysis ? Math.max(1, Math.ceil(analysis.totalVolume / flowRate * 60)) : '',
    };
  });
  readonly demoPlans = computed(() => this.demo.getPlans(this.demoParcelId()));
  readonly demoStats = this.demo.statistics;
  readonly demoHistory = computed(() => this.demo.getHistory({
    parcelId: this.demoParcelId(),
    status: this.demoHistoryStatus(),
    from: this.demoHistoryFrom(),
    to: this.demoHistoryTo(),
  } satisfies DemoHistoryFilter));
  readonly demoCalendarTitle = computed(() => {
    const anchor = this.demoCalendarMonth();
    if (this.demoCalendarView() === 'month') {
      return new Intl.DateTimeFormat('fr-FR', {month: 'long', year: 'numeric'}).format(anchor);
    }
    const start = this.weekStart(anchor);
    const end = new Date(start.getFullYear(), start.getMonth(), start.getDate() + 6);
    const format = new Intl.DateTimeFormat('fr-FR', {day: '2-digit', month: 'short'});
    return `${format.format(start)} – ${format.format(end)} ${end.getFullYear()}`;
  });
  readonly demoCalendarDays = computed(() => {
    const month = this.demoCalendarMonth();
    const weekView = this.demoCalendarView() === 'week';
    const first = weekView ? month : new Date(month.getFullYear(), month.getMonth(), 1);
    const start = this.weekStart(first);
    const plans = this.demoPlans();
    return Array.from({length: weekView ? 7 : 42}, (_, index) => {
      const date = new Date(start.getFullYear(), start.getMonth(), start.getDate() + index);
      const dateKey = this.localDate(date);
      return {
        date,
        key: dateKey,
        current: weekView || date.getMonth() === month.getMonth(),
        plans: plans.filter(plan => plan.date === dateKey && plan.status !== 'CANCELLED'),
      };
    });
  });
  readonly demoNeedChange = computed(() => {
    const previous = this.previousDemoAnalysis();
    const current = this.demoAnalysis();
    if (!previous || !current) return null;
    const millimeters = Math.round((current.totalNetNeed - previous.totalNetNeed) * 10) / 10;
    return {
      millimeters,
      percent: previous.totalNetNeed
        ? Math.round(millimeters / previous.totalNetNeed * 1000) / 10
        : null,
    };
  });
  readonly demoChart = computed(() => {
    const days = this.demoAnalysis()?.forecast ?? [];
    if (days.length < 2) return {etc: '', need: '', forecastEtc: '', forecastNeed: '', max: 0};
    const max = Math.max(1, ...days.map(day => day.etc));
    const points = (values: number[], x: number, width: number, y: number, height: number) => values.map((value, index) =>
      `${x + width * index / (values.length - 1)},${y - height * value / max}`).join(' ');
    return {
      etc: points(days.map(day => day.etc), 40, 450, 170, 150),
      need: points(days.map(day => day.netNeed), 40, 450, 170, 150),
      forecastEtc: points(days.map(day => day.etc), 80, 600, 260, 240),
      forecastNeed: points(days.map(day => day.netNeed), 80, 600, 260, 240),
      max,
    };
  });
  readonly demoMonthlyHistory = computed(() => {
    const now = new Date();
    const plans = this.demo.getPlans();
    return Array.from({length: 6}, (_, index) => {
      const month = new Date(now.getFullYear(), now.getMonth() - 5 + index, 1);
      const key = `${month.getFullYear()}-${String(month.getMonth() + 1).padStart(2, '0')}`;
      const rows = plans.filter(plan => {
        const date = plan.completedAt ?? `${plan.date}T00:00:00`;
        return date.slice(0, 7) === key && plan.status === 'COMPLETED';
      });
      return {
        key,
        label: new Intl.DateTimeFormat('fr-FR', {month: 'short'}).format(month),
        volume: rows.reduce((sum, plan) => sum + (plan.actualVolumeM3 ?? 0), 0),
        count: rows.length,
      };
    });
  });
  readonly hasDemoMonthlyHistory = computed(() => this.demoMonthlyHistory().some(month => month.count > 0));
  readonly demoMonthlyMax = computed(() => Math.max(1, ...this.demoMonthlyHistory().map(row => row.volume)));
  readonly demoParcelHistory = computed(() => this.demoParcels.map(parcel => {
    const rows = this.demo.getPlans().filter(plan => plan.parcelId === parcel.id && plan.status === 'COMPLETED');
    return {
      ...parcel,
      count: rows.length,
      actualVolumeM3: rows.reduce((sum, plan) => sum + (plan.actualVolumeM3 ?? 0), 0),
    };
  }));
  readonly demoToday = this.localDate(new Date());
  readonly demoTomorrow = this.dateOffset(this.demoToday, 1);
  readonly rows = signal<IrrigationCalculation[]>([]);
  readonly selected = signal<IrrigationCalculation | null>(null);
  readonly page = signal(0);
  readonly totalPages = signal(0);

  assignAdvisor() {
    const row = this.selected();
    if (!row || row.status !== 'COMPLETED' || row.humanDecision || this.advisorSaving()) return;
    this.advisorSaving.set(true);
    this.advisorMessage.set('');
    this.api.assignAdvisor(row.taskId, 'conseiller.demo@ardalkhair.local').pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: updated => {
        this.selected.set(updated);
        this.rows.update(rows => rows.map(item => item.taskId === updated.taskId ? updated : item));
        this.advisorSaving.set(false);
        this.advisorMessage.set('Calcul transmis au conseiller.');
      },
      error: error => {
        this.advisorSaving.set(false);
        this.advisorMessage.set(this.errorMessage(error));
      },
    });
  }

  constructor() {
    this.loadParcels();
  }

  ngOnDestroy() { this.refreshTimer?.unsubscribe(); }

  loadParcels() {
    this.parcelsLoading.set(true);
    this.parcelError.set('');
    this.parcelsApi.list().pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: parcels => {
        this.parcels.set(parcels);
        this.parcelsLoading.set(false);
        if (parcels.length) {
          const savedId = localStorage.getItem(this.parcelSelectionKey) ?? sessionStorage.getItem(this.parcelSelectionKey);
          this.chooseParcel(parcels.find(parcel => parcel.id === savedId)?.id ?? parcels[0].id);
        } else {
          this.initializeDemo();
        }
      },
      error: () => {
        this.parcelsLoading.set(false);
        this.parcelError.set('');
        this.initializeDemo();
      },
    });
  }

  toggleParamEditor() {
    const summary = this.activeParcelSummary();
    if (!this.showParamEditor()) {
      this.overrideCrop.set(summary.crop);
      this.overrideArea.set(summary.area);
      this.overrideKc.set(summary.kc);
      this.overrideEfficiency.set(Math.round(summary.efficiency * 100));
    }
    this.showParamEditor.update(open => !open);
  }

  applyParameters(crop: string, area: string, kc: string, efficiencyPct: string) {
    const parsedArea = Number(area);
    const parsedKc = Number(kc);
    const parsedEff = Number(efficiencyPct);
    this.overrideCrop.set(crop.trim() || null);
    this.overrideArea.set(Number.isFinite(parsedArea) && parsedArea > 0 ? parsedArea : null);
    this.overrideKc.set(Number.isFinite(parsedKc) && parsedKc > 0 ? parsedKc : null);
    this.overrideEfficiency.set(Number.isFinite(parsedEff) && parsedEff > 0 && parsedEff <= 100 ? parsedEff / 100 : null);
    this.showParamEditor.set(false);
    this.recomputeCurrentAnalysis();
  }

  recomputeCurrentAnalysis() {
    const summary = this.activeParcelSummary();
    const adj = this.view() === 'recalculation' ? this.demoAdjustmentPercent() : 0;
    const analysis = this.estimation.estimate({
      parcelId: summary.id,
      parcelName: summary.name,
      crop: summary.crop,
      areaHa: summary.area,
      kc: summary.kc,
      irrigationEfficiency: summary.efficiency,
      growthStage: summary.stage,
      adjustmentPercent: adj,
    });
    const previous = this.view() === 'recalculation' ? (this.fallbackAnalysis() ?? this.demoAnalysis()) : null;
    this.fallbackAnalysis.set(analysis);
    this.demo.saveAnalysis(analysis, previous);
    this.persistState();
  }

  private persistState() {
    const pid = this.parcelId() || this.demoParcelId();
    if (!pid) return;
    try {
      const store = JSON.parse(localStorage.getItem(this.stateStorageKey) ?? '{}') as Record<string, unknown>;
      store[`${this.view()}:${pid}`] = {
        overrideCrop: this.overrideCrop(),
        overrideArea: this.overrideArea(),
        overrideKc: this.overrideKc(),
        overrideEfficiency: this.overrideEfficiency(),
        adjustmentPercent: this.demoAdjustmentPercent(),
        analysis: this.fallbackAnalysis(),
      };
      localStorage.setItem(this.stateStorageKey, JSON.stringify(store));
    } catch { /* ignore storage quota */ }
  }

  private restoreState(pid: string) {
    if (!pid) return;
    try {
      const store = JSON.parse(localStorage.getItem(this.stateStorageKey) ?? '{}') as Record<string, {
        overrideCrop?: string | null;
        overrideArea?: number | null;
        overrideKc?: number | null;
        overrideEfficiency?: number | null;
        adjustmentPercent?: number;
        analysis?: DemoAnalysis | null;
      }>;
      const saved = store[`${this.view()}:${pid}`];
      if (!saved) return;
      this.overrideCrop.set(saved.overrideCrop ?? null);
      this.overrideArea.set(saved.overrideArea ?? null);
      this.overrideKc.set(saved.overrideKc ?? null);
      this.overrideEfficiency.set(saved.overrideEfficiency ?? null);
      if (typeof saved.adjustmentPercent === 'number') this.demo.adjustmentPercent.set(saved.adjustmentPercent);
      if (saved.analysis) {
        this.fallbackAnalysis.set(saved.analysis);
        this.demo.saveAnalysis(saved.analysis, null);
      }
    } catch { /* ignore malformed storage */ }
  }

  private clearPersistedState() {
    const pid = this.parcelId() || this.demoParcelId();
    if (!pid) return;
    try {
      const store = JSON.parse(localStorage.getItem(this.stateStorageKey) ?? '{}') as Record<string, unknown>;
      delete store[`${this.view()}:${pid}`];
      localStorage.setItem(this.stateStorageKey, JSON.stringify(store));
    } catch { /* ignore */ }
  }

  resetView() {
    this.formError.set('');
    this.reportError.set('');
    this.advisorMessage.set('');
    this.demoError.set('');
    this.demoPlanError.set('');
    this.overrideCrop.set(null);
    this.overrideArea.set(null);
    this.overrideKc.set(null);
    this.overrideEfficiency.set(null);
    this.showParamEditor.set(false);
    this.demo.adjustmentPercent.set(0);
    this.demoHistoryStatus.set('ALL');
    this.demoHistoryFrom.set('');
    this.demoHistoryTo.set('');
    this.comparison.set(false);
    this.fallbackAnalysis.set(null);
    this.selected.set(null);
    this.submittedTask = null;
    this.waiting.set(false);
    this.clearPersistedState();
  }

  startNewAnalysis() {
    this.resetView();
    if (this.parcels().length) {
      this.submit();
    } else {
      this.recomputeCurrentAnalysis();
    }
  }

  toggleDemoMode(enabled: boolean) {
    this.demo.setDemoMode(enabled);
  }

  private initializeDemo() {
    this.parcelError.set('');
    this.historyError.set('');
    this.parcelsLoading.set(false);
    const savedId = this.demoParcelId();
    const id = this.demo.getParcel(savedId) ? savedId : this.demo.parcels[0]?.id ?? '';
    if (id !== savedId) this.demo.selectParcel(id);
    this.parcelId.set(id);
    this.selected.set(null);
    this.rows.set([]);
    this.demoError.set('');
    if (id) this.runDemoAnalysis();
  }

  chooseDemoParcel(id: string) {
    if (!this.demo.getParcel(id)) return;
    this.demo.selectParcel(id);
    this.parcelId.set(id);
    this.demoError.set('');
    this.demoPlanError.set('');
    this.showDemoPlanForm.set(false);
    this.editingDemoPlan.set(null);
    this.runDemoAnalysis();
  }

  runDemoAnalysis() {
    const parcelId = this.demoParcelId();
    if (!parcelId) return;
    try {
      const previous = this.view() === 'recalculation'
        ? this.demoAnalysis() ?? this.demo.generateAnalysis(parcelId, 0)
        : null;
      const next = this.demo.generateAnalysis(parcelId,
        this.view() === 'recalculation' ? this.demoAdjustmentPercent() : 0);
      this.demo.saveAnalysis(next, previous);
      this.demoError.set('');
    } catch (error) {
      this.demoError.set(error instanceof Error ? error.message : 'Le scénario n’a pas pu être calculé.');
    }
  }

  setDemoAdjustment(value: string) {
    this.demo.adjustmentPercent.set(Number(value));
  }

  setDemoHistoryStatus(value: string) {
    const statuses: DemoPlanStatus[] = ['PLANNED', 'COMPLETED', 'POSTPONED', 'CANCELLED'];
    this.demoHistoryStatus.set(value === 'ALL' || statuses.includes(value as DemoPlanStatus)
      ? value as DemoPlanStatus | 'ALL'
      : 'ALL');
  }

  changeDemoMonth(delta: number) {
    const month = this.demoCalendarMonth();
    this.demoCalendarMonth.set(this.demoCalendarView() === 'week'
      ? new Date(month.getFullYear(), month.getMonth(), month.getDate() + delta * 7)
      : new Date(month.getFullYear(), month.getMonth() + delta, 1));
  }

  setDemoCalendarView(view: 'month' | 'week') {
    this.demoCalendarView.set(view);
  }

  private weekStart(date: Date) {
    return new Date(date.getFullYear(), date.getMonth(), date.getDate() - ((date.getDay() + 6) % 7));
  }

  saveDemoPlan(date: string, time: string, volume: string, duration: string, notes: string) {
    const input = {
      parcelId: this.demoParcelId(),
      date,
      time,
      estimatedVolumeM3: Number(volume),
      durationMinutes: Number(duration),
      notes,
    };
    try {
      const current = this.editingDemoPlan();
      if (current) this.demo.updatePlanning(current.id, input);
      else this.demo.addPlanning(input);
      this.showDemoPlanForm.set(false);
      this.editingDemoPlan.set(null);
      this.demoPlanError.set('');
    } catch (error) {
      this.demoPlanError.set(error instanceof Error ? error.message : 'Le programme n’a pas pu être enregistré.');
    }
  }

  editDemoPlan(plan: DemoPlanning) {
    this.editingDemoPlan.set(plan);
    this.showDemoPlanForm.set(true);
    this.demoPlanError.set('');
  }

  finishDemoPlan(plan: DemoPlanning, actualVolume: string) {
    try {
      const volume = actualVolume.trim() === '' ? Number.NaN : Number(actualVolume);
      this.demo.markAsCompleted(plan.id, volume);
      this.demoPlanError.set('');
    } catch (error) {
      this.demoPlanError.set(error instanceof Error ? error.message : 'L’exécution n’a pas pu être enregistrée.');
    }
  }

  postponeDemoPlan(plan: DemoPlanning, date: string) {
    try {
      this.demo.markAsPostponed(plan.id, date);
      this.demoPlanError.set('');
    } catch (error) {
      this.demoPlanError.set(error instanceof Error ? error.message : 'Le programme n’a pas pu être reporté.');
    }
  }

  cancelDemoPlan(plan: DemoPlanning) {
    try {
      this.demo.markAsCancelled(plan.id);
      this.demoPlanError.set('');
    } catch (error) {
      this.demoPlanError.set(error instanceof Error ? error.message : 'Le programme n’a pas pu être annulé.');
    }
  }

  demoStatusLabel(status: DemoPlanStatus) {
    return {
      PLANNED: 'Planifiée',
      COMPLETED: 'Terminée',
      POSTPONED: 'Reportée',
      CANCELLED: 'Annulée',
    }[status];
  }

  private localDate(date: Date) {
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
  }

  private dateOffset(date: string, days: number) {
    const [year, month, day] = date.split('-').map(Number);
    return this.localDate(new Date(year, month - 1, day + days));
  }

  chooseParcel(id: string) {
    this.parcelId.set(id);
    if (id) {
      sessionStorage.setItem(this.parcelSelectionKey, id);
      localStorage.setItem(this.parcelSelectionKey, id);
    } else {
      sessionStorage.removeItem(this.parcelSelectionKey);
      localStorage.removeItem(this.parcelSelectionKey);
    }
    this.historyLoading.set(false);
    this.submittedTask = null;
    this.waiting.set(false);
    this.formError.set('');
    this.overrideCrop.set(null);
    this.overrideArea.set(null);
    this.overrideKc.set(null);
    this.overrideEfficiency.set(null);
    this.fallbackAnalysis.set(null);
    this.selected.set(null);
    this.rows.set([]);
    this.page.set(0);
    this.totalPages.set(0);
    if (id) this.restoreState(id);
    this.loadHistory(0);
  }

  submit() {
    const operation = this.operation();
    if (!operation || !this.parcelId() || this.submitting() || this.waiting()) return;
    this.useFallbackForSelectedParcel();
    const automaticOperation = operation === 'FORECAST' ? 'FORECAST' : 'RECOMMENDATION';
    this.submitting.set(true);
    this.formError.set('');
    this.api.submitAutomatic(this.parcelId(), automaticOperation).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: request => {
        this.submitting.set(false);
        this.waiting.set(true);
        this.submittedTask = request.taskId;
        this.loadHistory(0);
      },
      error: error => {
        this.submitting.set(false);
        console.warn('Le moteur d’irrigation est indisponible; estimation locale appliquée.', error);
        this.useFallbackForSelectedParcel();
      },
    });
  }

  private useFallbackForSelectedParcel() {
    const summary = this.activeParcelSummary();
    const adj = this.view() === 'recalculation' ? this.demoAdjustmentPercent() : 0;
    const analysis = this.estimation.estimate({
      parcelId: summary.id,
      parcelName: summary.name,
      crop: summary.crop,
      areaHa: summary.area,
      kc: summary.kc,
      irrigationEfficiency: summary.efficiency,
      growthStage: summary.stage,
      adjustmentPercent: adj,
    });
    const previous = this.view() === 'recalculation' ? (this.fallbackAnalysis() ?? this.demoAnalysis()) : null;
    this.fallbackAnalysis.set(analysis);
    this.demo.saveAnalysis(analysis, previous);
    this.persistState();
    this.formError.set('');
    this.waiting.set(false);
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
          if (current?.status === 'FAILED' || current?.scientificOutcome === 'ABSTAINED') {
            console.warn('Le moteur d’irrigation n’a pas produit de résultat; estimation locale appliquée.', current.errorDetail);
            this.useFallbackForSelectedParcel();
          } else if (
            current?.status === 'COMPLETED'
            && current.result
            && current.taskId === this.submittedTask
            && this.hasVisibleCalculationOutput(current.result)
          ) {
            this.fallbackAnalysis.set(null);
          }
          const active = dashboard.pendingCalculations.some(row => !this.operation() || row.operation === this.operation());
          this.waiting.set(active);
          if (this.submittedTask && !this.active(current)) this.submittedTask = null;
          this.historyLoading.set(false);
          if (active) this.refreshTimer = timer(4000).subscribe(() => this.loadHistory(page, true));
        },
        error: error => {
          this.historyError.set('');
          this.historyLoading.set(false);
          console.warn('L’historique connecté est indisponible; conservation de l’estimation locale.', error);
          if (!this.fallbackAnalysis()) this.useFallbackForSelectedParcel();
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

  private hasVisibleCalculationOutput(result: IrrigationResult) {
    const proposal = this.decision(result);
    const moistureForecast = result.soil_moisture_forecast;
    const values = [
      proposal?.net_dose_mm,
      proposal?.gross_dose_mm,
      proposal?.recommended_water_mm,
      proposal?.total_water_volume_m3,
      proposal?.water_volume_m3,
      proposal?.estimated_duration_minutes,
      proposal?.duration_minutes,
    ];
    return values.some(value => value != null && Number.isFinite(value))
      || (result.evapotranspiration_series?.some(point => point.et0_mm_day != null || point.etc_mm_day != null) ?? false)
      || (result.water_needs_series?.some(point => point.projected_deficit_mm != null) ?? false)
      || (Array.isArray(moistureForecast) && moistureForecast.length > 0);
  }

  decisionLabel(decision: string) {
    const labels: Record<string, string> = {
      NO_IRRIGATION: 'Irrigation non nécessaire', IRRIGATE_NOW: 'Irrigation à envisager maintenant',
      SCHEDULE_IRRIGATION: 'Irrigation à planifier', POSTPONE_IRRIGATION: 'Irrigation à reporter',
      INSUFFICIENT_DATA: 'Estimation locale disponible', LOW_CONFIDENCE: 'Estimation indicative',
    };
    return labels[decision] ?? decision;
  }

  select(row: IrrigationCalculation) {
    this.submittedTask = null;
    this.selected.set(row);
  }

  downloadReport(row: IrrigationCalculation) {
    if (row.status !== 'COMPLETED' || !row.result || this.reportSaving()) return;
    this.reportSaving.set(true);
    this.reportError.set('');
    this.reportApi.createAndDownload('irrigation', {
      taskId: row.taskId, parcelId: this.parcelId(),
      parcelName: this.parcels().find(parcel => parcel.id === this.parcelId())?.nom ?? null,
      operation: row.operation,
      scientificOutcome: row.scientificOutcome, createdAt: row.createdAt, result: row.result,
      humanDecision: row.humanDecision, humanNote: row.humanNote,
    }).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: () => this.reportSaving.set(false),
      error: error => {
        this.reportSaving.set(false);
        this.reportError.set(error.error?.detail?.trim() || error.error?.message?.trim()
          || 'Impossible de générer le rapport PDF.');
      },
    });
  }

  status(row: IrrigationCalculation) {
    if (row.status === 'FAILED' || row.scientificOutcome === 'ABSTAINED') return 'Estimation agronomique';
    switch (row.status) {
      case 'QUEUED': return 'En attente';
      case 'PUBLISHED': return 'Calcul en cours';
      case 'EXPIRED': return 'Expirée';
      case 'COMPLETED': return 'Terminée';
    }
  }

  warnings(result: IrrigationCalculation['result']) {
    return (result?.warnings?.filter((value): value is string => typeof value === 'string') ?? [])
      .filter(message => !this.isTechnicalMessage(message));
  }

  visibleExplanations(row: IrrigationCalculation, result: IrrigationResult): string[] {
    if (row.scientificOutcome === 'ABSTAINED' || row.status === 'FAILED') return [];
    const messages = this.decision(result)?.explanation_fr ?? [];
    return messages.filter((message): message is string =>
      typeof message === 'string' && !this.isTechnicalMessage(message));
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
      || normalized.includes('caractéristiques agronomiques')
      || normalized.includes('contraintes d’irrigation')
      || normalized.includes('contraintes d\'irrigation')
      || normalized.includes('donnée météo ne respecte pas');
  }

  getCalculationMode(result: IrrigationResult | undefined): 'REAL' | 'ESTIMATIVE' | 'SIMULATION' | null {
    if (!result) return null;
    const mode = (result.metadata?.mode || result.mode || '').toLowerCase();
    if (mode === 'simulation') return 'SIMULATION';
    if (mode === 'estimative' || mode === 'estimated') return 'ESTIMATIVE';
    if (mode === 'real' && result.metadata?.operationally_validated === true) return 'REAL';
    return null;
  }

  getConfidenceLabel(confidence: string | undefined): string {
    if (!confidence) return 'NON ÉVALUÉE';
    switch (confidence.toUpperCase()) {
      case 'HIGH': case 'ELEVEE': case 'ÉLEVÉE': return 'ÉLEVÉE';
      case 'MEDIUM': case 'MOYENNE': return 'MOYENNE';
      case 'LOW': case 'FAIBLE': return 'FAIBLE';
      default: return confidence.toUpperCase();
    }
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
        case 503: {
          const detail = error.error?.detail;
          return typeof detail === 'string' && detail.trim() ? detail : 'Le service d’irrigation est indisponible. Réessayez dans quelques instants.';
        }
      }
    }
    return 'Le service d’irrigation est indisponible. Réessayez dans quelques instants.';
  }
}
