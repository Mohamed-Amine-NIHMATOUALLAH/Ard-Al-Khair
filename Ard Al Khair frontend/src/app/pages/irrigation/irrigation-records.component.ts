import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, effect, inject, input, signal, untracked } from '@angular/core';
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
  readonly pendingDecision = signal<{plan: IrrigationPlan; action: 'confirm' | 'reject' | 'cancel'} | null>(null);

  constructor() {
    effect(() => {
      const parcel = this.parcel();
      const mode = this.mode();
      untracked(() => {
        this.section.set(mode === 'recalculation' ? 'recalculation' : 'plans');
        this.savedCalculation.set(null);
        this.pendingDecision.set(null);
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

  finalizeDecision(reason: string) {
    const decision = this.pendingDecision();
    if (!decision || (decision.action !== 'confirm' && !reason.trim())) return;
    this.mutate(this.api.decidePlan(decision.plan.id, decision.action, reason.trim()), () => {
      this.pendingDecision.set(null);
      this.load();
    });
  }

  planStatus(status: IrrigationPlan['status']) {
    return {PROPOSED: 'Proposé', CONFIRMED: 'Confirmé', REJECTED: 'Rejeté', CANCELLED: 'Annulé', SUPERSEDED: 'Remplacé'}[status];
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
}
