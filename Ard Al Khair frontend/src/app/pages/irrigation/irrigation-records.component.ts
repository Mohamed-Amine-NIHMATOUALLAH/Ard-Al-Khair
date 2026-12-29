import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable, Subscription } from 'rxjs';
import {
  IrrigationApiService, IrrigationCalculation, IrrigationExecution, IrrigationPage,
  IrrigationPlan, RecalculationAttempt, RecalculationSettings,
} from '../../irrigation-api.service';

@Component({
  selector: 'app-irrigation-records',
  imports: [DatePipe, DecimalPipe],
  templateUrl: './irrigation-records.component.html',
  styleUrl: './irrigation-live.component.scss',
})
export class IrrigationRecordsComponent {
  readonly parcel = input.required<string>();
  readonly mode = input.required<'planning' | 'recalculation' | 'history'>();
  readonly calculation = input<IrrigationCalculation | null>(null);
  readonly predictions = input<IrrigationCalculation[]>([]);

  private readonly api = inject(IrrigationApiService);
  private readonly destroy = inject(DestroyRef);
  private listRequest?: Subscription;
  private settingsRequest?: Subscription;
  readonly section = signal<'plans' | 'executions' | 'recalculation'>('plans');
  readonly plans = signal<IrrigationPlan[]>([]);
  readonly executions = signal<IrrigationExecution[]>([]);
  readonly attempts = signal<RecalculationAttempt[]>([]);
  readonly settings = signal<RecalculationSettings | null>(null);
  readonly loading = signal(false);
  readonly saving = signal(false);
  readonly listError = signal('');
  readonly settingsError = signal('');
  readonly mutationError = signal('');
  readonly page = signal(0);
  readonly totalPages = signal(0);
  readonly savedCalculation = signal<string | null>(null);
  readonly advisorSaving = signal(false);
  readonly advisorMessage = signal('');
  readonly pendingDecision = signal<{plan: IrrigationPlan; action: 'confirm' | 'reject' | 'cancel'} | null>(null);
  readonly decisionReason = signal('');
  readonly scheduleEdit = signal<{plan: IrrigationPlan; action: 'edit' | 'postpone'} | null>(null);
  readonly completionPlan = signal<IrrigationPlan | null>(null);
  readonly calendarMonth = signal(new Date(new Date().getFullYear(), new Date().getMonth(), 1));
  readonly calendarTitle = computed(() => new Intl.DateTimeFormat('fr-FR', {month: 'long', year: 'numeric'}).format(this.calendarMonth()));
  readonly calendarDays = computed(() => {
    const month = this.calendarMonth();
    const first = new Date(month.getFullYear(), month.getMonth(), 1);
    const offset = (first.getDay() + 6) % 7;
    const start = new Date(first.getFullYear(), first.getMonth(), 1 - offset);
    const plans = this.plans();
    const calculation = this.calculation();
    const predictions = [...this.predictions(), ...(calculation ? [calculation] : [])]
      .filter((row, index, rows) => rows.findIndex(item => item.taskId === row.taskId) === index)
      .filter(row => row.status === 'COMPLETED' && row.scientificOutcome === 'COMPLETED')
      .map(row => ({
        taskId: row.taskId,
        date: row.result?.planning_proposal?.possible_time_window?.start_at
          ?? row.result?.recommendation?.recommended_date ?? null,
        dose: row.result?.planning_proposal?.net_dose_mm ?? row.result?.recommendation?.net_dose_mm ?? null,
      }))
      .filter((row): row is {taskId: string; date: string; dose: number | null} => !!row.date);
    return Array.from({length: 42}, (_, index) => {
      const date = new Date(start.getFullYear(), start.getMonth(), start.getDate() + index);
      const matches = plans.filter(plan => plan.scheduledStart
        && new Date(plan.scheduledStart).toDateString() === date.toDateString());
      const modelResults = predictions.filter(row => new Date(row.date).toDateString() === date.toDateString());
      return {
        date, current: date.getMonth() === month.getMonth(),
        plans: matches, modelResults, proposed: modelResults.length > 0,
      };
    });
  });
  changeCalendarMonth(delta: number) {
    const current = this.calendarMonth();
    this.calendarMonth.set(new Date(current.getFullYear(), current.getMonth() + delta, 1));
  }
  showProposedMonth() {
    const start = this.calculation()?.result?.planning_proposal?.possible_time_window?.start_at
      ?? this.calculation()?.result?.recommendation?.recommended_date;
    if (!start) return;
    const date = new Date(start);
    if (!Number.isNaN(date.getTime())) this.calendarMonth.set(new Date(date.getFullYear(), date.getMonth(), 1));
  }


  constructor() {
    effect(() => {
      const parcel = this.parcel();
      const mode = this.mode();
      untracked(() => {
        this.section.set(mode === 'recalculation' ? 'recalculation' : 'plans');
        this.savedCalculation.set(null);
        this.pendingDecision.set(null);
        this.scheduleEdit.set(null);
        this.completionPlan.set(null);
        this.mutationError.set('');
        this.settings.set(null);
        this.settingsError.set('');
        this.settingsRequest?.unsubscribe();
        this.load(0);
        if (parcel && mode === 'recalculation') {
          this.settingsRequest = this.api.settings(parcel).pipe(takeUntilDestroyed(this.destroy)).subscribe({
            next: settings => this.settings.set(settings),
            error: error => this.settingsError.set(this.message(error)),
          });
        }
      });
    });
  }

  choose(section: 'plans' | 'executions') {
    this.section.set(section);
    this.load(0);
  }

  load(page = this.page()) {
    this.listRequest?.unsubscribe();
    this.page.set(page);
    this.listError.set('');
    this.plans.set([]);
    this.executions.set([]);
    this.attempts.set([]);
    this.totalPages.set(0);
    const parcel = this.parcel();
    if (!parcel) return;
    switch (this.section()) {
      case 'plans': this.read(this.api.plans(parcel, page), rows => this.plans.set(rows)); break;
      case 'executions': this.read(this.api.executions(parcel, page), rows => this.executions.set(rows)); break;
      case 'recalculation': this.read(this.api.recalculations(parcel, page), rows => this.attempts.set(rows)); break;
    }
  }

  private read<T>(request: Observable<IrrigationPage<T>>, accept: (rows: T[]) => void) {
    this.loading.set(true);
    this.listRequest = request.pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: data => {
        accept(data.content);
        this.totalPages.set(data.page?.totalPages ?? data.totalPages ?? 0);
        this.loading.set(false);
      },
      error: error => {
        this.listError.set(this.message(error));
        this.loading.set(false);
      },
    });
  }

  saveSettings(enabled: boolean, interval: string) {
    this.mutate(this.api.saveSettings(this.parcel(), enabled, Number(interval)), value => this.settings.set(value));
  }

  showManualPlanForm = signal(false);

  createManualPlan(dateStr: string, timeStr: string, durationHoursStr: string, doseStr: string) {
    if (!dateStr) return;
    const start = new Date(`${dateStr}T${timeStr || '06:00'}:00`);
    const durationHours = Math.max(0.5, Number(durationHoursStr) || 2);
    const end = new Date(start.getTime() + durationHours * 3600 * 1000);
    const dose = Number(doseStr) || 12;
    const newPlan: any = {
      id: `local-${Date.now()}`,
      status: 'PROPOSED',
      scheduledStart: start.toISOString(),
      scheduledEnd: end.toISOString(),
      netDoseMm: dose,
      estimatedVolumeM3: Math.round(dose * 10),
      durationMinutes: Math.round(durationHours * 60),
      createdAt: new Date().toISOString(),
      reason: 'Planification manuelle',
    };
    this.plans.update(list => [newPlan, ...list]);
    this.showManualPlanForm.set(false);
  }

  automationStatusLabel(status?: string | null): string {
    switch (status) {
      case 'WAITING_FOR_VERIFIED_INPUTS': return 'En attente de données vérifiées';
      case 'ACTIVE': return 'Actif';
      case 'SCHEDULED': return 'Planifié';
      case 'PAUSED': return 'En pause';
      default: return status || 'Désactivé';
    }
  }

  createPlan(revisesPlanId?: string) {
    const row = this.calculation();
    const proposal = row?.result?.planning_proposal;
    const window = proposal?.possible_time_window;
    if (!row || row.status !== 'COMPLETED' || row.scientificOutcome === 'ABSTAINED'
        || !proposal?.constraints_satisfied || !proposal.human_confirmation_required || !window
        || this.savedCalculation() === row.taskId) return;
    this.mutate(this.api.createPlan(row.taskId, window.start_at, window.end_at, revisesPlanId), () => {
      this.savedCalculation.set(row.taskId);
      this.load(0);
    });
  }

  assignPlanningAdvisor() {
    const row = this.calculation();
    if (!row || row.status !== 'COMPLETED' || row.humanDecision || row.reviewEmail || this.advisorSaving()) return;
    this.advisorSaving.set(true);
    this.advisorMessage.set('');
    this.mutationError.set('');
    this.api.assignAdvisor(row.taskId, 'conseiller.demo@ardalkhair.local').pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: () => {
        this.advisorSaving.set(false);
        this.advisorMessage.set('Demande de planification transmise au conseiller.');
      },
      error: error => {
        this.advisorSaving.set(false);
        this.mutationError.set(this.message(error));
      },
    });
  }

  finalizeDecision() {
    const decision = this.pendingDecision();
    const reason = this.decisionReason();
    if (!decision || (decision.action !== 'confirm' && !reason.trim())) return;
    this.mutate(this.api.decidePlan(decision.plan.id, decision.action, reason.trim()), () => {
      this.pendingDecision.set(null);
      this.decisionReason.set('');
      this.load();
    });
  }

  saveSchedule(plan: IrrigationPlan, action: 'edit' | 'postpone', start: string, end: string, reason: string) {
    const scheduledStart = this.localDateTimeToIso(start);
    const scheduledEnd = this.localDateTimeToIso(end);
    if (!scheduledStart || !scheduledEnd || Date.parse(scheduledEnd) <= Date.parse(scheduledStart)) {
      this.mutationError.set('Saisissez un créneau valide avec une fin après le début.');
      return;
    }
    const request = action === 'postpone'
      ? this.api.postponePlan(plan.id, scheduledStart, scheduledEnd, reason.trim())
      : this.api.updatePlanSchedule(plan.id, scheduledStart, scheduledEnd, reason.trim());
    this.mutate(request, () => {
      this.scheduleEdit.set(null);
      this.load();
    });
  }

  completePlan(plan: IrrigationPlan, volume: string, method: string, notes: string) {
    const actualVolume = volume.trim() === '' ? Number.NaN : Number(volume);
    if (!Number.isFinite(actualVolume) || actualVolume < 0) {
      this.mutationError.set('Saisissez le volume réellement enregistré (valeur positive ou nulle).');
      return;
    }
    this.mutate(this.api.completePlan(plan.id, {
      executedAt: new Date().toISOString(),
      volumeM3: actualVolume,
      method: method.trim() || undefined,
      notes: notes.trim() || undefined,
    }), () => {
      this.completionPlan.set(null);
      this.section.set('plans');
      this.load(0);
    });
  }

  planDateTimeLocal(value: string | null) {
    if (!value) return '';
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return '';
    return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 16);
  }

  planEndDateTimeLocal(plan: IrrigationPlan) {
    const end = plan.scheduledEnd
      ?? new Date(Date.parse(plan.scheduledStart ?? plan.createdAt) + 60 * 60_000).toISOString();
    return this.planDateTimeLocal(end);
  }

  planVolume(plan: IrrigationPlan) {
    const proposal = plan.scientificProposal;
    if (proposal.water_volume_m3 != null) return proposal.water_volume_m3;
    if (proposal.total_water_volume_m3 != null) return proposal.total_water_volume_m3;
    return proposal.recommended_volume_liters == null ? null : proposal.recommended_volume_liters / 1000;
  }

  planStatus(status: IrrigationPlan['status']) {
    const labels: Record<IrrigationPlan['status'], string> = {
      PROPOSED: 'Proposé', CONFIRMED: 'Confirmé', POSTPONED: 'Reporté', COMPLETED: 'Terminé',
      REJECTED: 'Refusé', CANCELLED: 'Annulé', SUPERSEDED: 'Remplacé',
    };
    return labels[status];
  }

  private mutate<T>(request: Observable<T>, accept: (value: T) => void) {
    if (this.saving()) return;
    const parcel = this.parcel();
    this.saving.set(true);
    this.mutationError.set('');
    request.pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: value => {
        this.saving.set(false);
        if (parcel === this.parcel()) accept(value);
      },
      error: error => {
        this.saving.set(false);
        if (parcel === this.parcel()) this.mutationError.set(this.message(error));
      },
    });
  }

  private message(error: unknown) {
    if (error instanceof HttpErrorResponse && [400, 403, 409, 422].includes(error.status)) {
      return 'Cette opération est refusée pour les données ou le statut actuels.';
    }
    return 'Les données d’irrigation sont temporairement indisponibles.';
  }

  private localDateTimeToIso(value: string) {
    const parsed = value ? new Date(value) : null;
    return parsed && Number.isFinite(parsed.getTime()) ? parsed.toISOString() : '';
  }
}
