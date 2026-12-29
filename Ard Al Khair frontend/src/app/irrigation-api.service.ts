import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export interface IrrigationContext {
  parcel_id: string;
  farm_id: string;
  crop_id: string;
  mode: 'operational';
}

export interface IrrigationInput {
  calculation_request: {schema_version: 'a07.v1'; context: IrrigationContext};
}

export type IrrigationOperation = 'FORECAST' | 'WATER_NEEDS' | 'RECOMMENDATION' | 'SCHEDULE' | 'RECALCULATE' | 'SCENARIOS';
export type IrrigationStatus = 'QUEUED' | 'PUBLISHED' | 'COMPLETED' | 'FAILED' | 'EXPIRED';

export interface IrrigationDecision {
  status?: string;
  decision?: string;
  explanation_fr?: string[];
  human_confirmation_required?: boolean;
  constraints_satisfied?: boolean;
  possible_time_window?: {start_at: string; end_at: string} | null;
  total_water_volume_m3?: number | null;
  irrigation_recommended?: boolean | null;
  recommended_date?: string | null;
  net_dose_mm?: number | null;
  gross_dose_mm?: number | null;
  recommended_water_mm?: number | null;
  recommended_volume_liters?: number | null;
  water_volume_m3?: number | null;
  duration_minutes?: number | null;
  estimated_duration_minutes?: number | null;
}

export interface IrrigationForecast {
  valid_at: string;
  horizon_hours: number;
  q10: number;
  q50: number;
  q90: number;
  unit: string;
}

export interface IrrigationResult {
  metadata?: {mode?: string; demonstration?: boolean; scenario_date?: string; operationally_validated?: boolean};
  mode?: string; // Mode de calcul: REAL, ESTIMATIVE, SIMULATION
  confidence?: string; // Niveau de confiance: HIGH, MEDIUM, LOW
  methodology?: string; // Méthodologie utilisée
  recommendation?: IrrigationDecision | null;
  planning_proposal?: IrrigationDecision | null;
  recalculation?: (IrrigationDecision & {
    previous_volume_m3?: number | null;
    proposed_volume_m3?: number | null;
    revision_required?: boolean;
  }) | null;
  scenario_comparison?: (IrrigationDecision & {scenarios?: Record<string, {
    status: string; net_dose_mm: number | null; gross_dose_mm: number | null; total_water_volume_m3: number | null;
  }>}) | null;
  current_conditions?: {
    source?: string; valid_at?: string; temperature_c?: number; relative_humidity_pct?: number; precipitation_mm?: number;
  } | null;
  soil_moisture_forecast?: IrrigationForecast[] | IrrigationDecision;
  soil_moisture_history?: {observation_date: string; soil_moisture_rootzone_m3_m3: number; unit?: string}[];
  evapotranspiration_series?: {date: string; et0_mm_day?: number | null; etc_mm_day?: number | null}[];
  precipitation_series?: {valid_at: string; precipitation_mm?: number | null}[];
  water_needs_series?: {date: string; projected_deficit_mm?: number | null}[];
  model_information?: {model_id?: string; context_days?: number};
  data_quality?: {observation_count?: number; sources?: string[]};
  warnings?: unknown[];
}

export interface IrrigationCalculation {
  taskId: string;
  parcelId: string;
  operation: IrrigationOperation;
  status: IrrigationStatus;
  scientificOutcome: 'COMPLETED' | 'ABSTAINED' | 'ESTIMATED' | null;
  createdAt: string;
  errorDetail: string | null;
  result: IrrigationResult | null;
  reviewEmail: string | null;
  humanDecision: 'CONFIRMED' | 'REJECTED' | null;
  humanNote: string | null;
  reviewedAt: string | null;
}

export interface IrrigationPlan {
  id: string;
  parcelId: string;
  recommendationId: string;
  revisesPlanId: string | null;
  status: 'PROPOSED' | 'CONFIRMED' | 'POSTPONED' | 'COMPLETED' | 'REJECTED' | 'CANCELLED' | 'SUPERSEDED';
  scientificProposal: IrrigationDecision;
  scheduledStart: string | null;
  scheduledEnd: string | null;
  creationReason: string | null;
  createdAt: string;
  confirmedAt: string | null;
  decidedBy: string | null;
  decisionReason: string | null;
  version: number;
}

export interface IrrigationExecution {
  id: string;
  parcelId: string;
  planId: string | null;
  executedAt: string;
  netDoseMm: number | null;
  grossDoseMm: number | null;
  volumeM3: number;
  durationMinutes: number | null;
  method: string | null;
  notes: string | null;
  recordedBy: string;
  createdAt: string;
  planStatus: IrrigationPlan['status'] | null;
  scheduledStart: string | null;
  plannedVolumeM3: number | null;
}

export interface RecalculationSettings {
  enabled: boolean;
  intervalHours: number;
  automationStatus: string;
  nextDueAt: string | null;
}

export interface RecalculationAttempt {
  id: string;
  status: string;
  reason: string | null;
  createdAt: string;
}

export interface IrrigationPage<T> {
  content: T[];
  totalPages?: number;
  page?: {totalPages: number};
}

@Injectable({providedIn: 'root'})
export class IrrigationApiService {
  private readonly http = inject(HttpClient);
  private readonly url = '/api/v1/irrigation';

  submit(operation: IrrigationOperation, context: IrrigationContext, payload: object, key: string) {
    return this.http.post<{taskId: string}>(this.url + '/calculations', {
      operation, parcelId: context.parcel_id, farmId: context.farm_id, cropId: context.crop_id, payload,
    }, {headers: {'Idempotency-Key': key}});
  }

  submitAutomatic(parcel: string, operation: 'RECOMMENDATION' | 'FORECAST' | 'WATER_NEEDS') {
    return this.http.post<{taskId: string}>(this.parcelPath(parcel, 'calculations/automatic'),
      {operation}, {headers: {'Idempotency-Key': crypto.randomUUID()}});
  }

  demonstration(operation: 'forecast' | 'recommendation' | 'schedule') {
    return this.http.get<IrrigationResult>('/api/v1/demo/irrigation/' + operation);
  }

  assigned(page = 0) {
    return this.http.get<IrrigationPage<IrrigationCalculation>>(this.url + '/advisor/calculations', {params: {page, size: 50}});
  }

  assignAdvisor(taskId: string, email: string) {
    return this.http.put<IrrigationCalculation>(this.url + '/calculations/' + encodeURIComponent(taskId) + '/review-assignment', {email});
  }

  review(taskId: string, confirmed: boolean, note: string) {
    return this.http.patch<IrrigationCalculation>(this.url + '/calculations/' + encodeURIComponent(taskId) + '/human-confirmation', {confirmed, note});
  }

  dashboard(parcel: string) {
    return this.http.get<{pendingCalculations: IrrigationCalculation[]}>(this.parcelPath(parcel, 'dashboard'));
  }

  history(parcel: string, page: number, operation?: IrrigationOperation) {
    return this.list<IrrigationCalculation>(parcel, 'recommendations', page, operation ? {operation} : {});
  }

  plans(parcel: string, page: number) {
    return this.list<IrrigationPlan>(parcel, 'plans', page);
  }

  createPlan(calculationJobId: string, scheduledStart: string, scheduledEnd: string, revisesPlanId?: string) {
    return this.http.post<IrrigationPlan>(this.url + '/plans', {calculationJobId, scheduledStart, scheduledEnd, revisesPlanId});
  }

  decidePlan(id: string, action: 'confirm' | 'reject' | 'cancel', reason?: string) {
    return this.http.post<IrrigationPlan>(this.url + '/plans/' + encodeURIComponent(id) + '/' + action,
      action === 'confirm' ? null : {reason});
  }

  updatePlanSchedule(id: string, scheduledStart: string, scheduledEnd: string, reason: string) {
    return this.http.put<IrrigationPlan>(this.url + '/plans/' + encodeURIComponent(id),
      {scheduledStart, scheduledEnd, reason});
  }

  postponePlan(id: string, scheduledStart: string, scheduledEnd: string, reason: string) {
    return this.http.post<IrrigationPlan>(this.url + '/plans/' + encodeURIComponent(id) + '/postpone',
      {scheduledStart, scheduledEnd, reason});
  }

  completePlan(id: string, execution: {
    executedAt: string;
    volumeM3: number;
    netDoseMm?: number;
    grossDoseMm?: number;
    durationMinutes?: number;
    method?: string;
    notes?: string;
  }) {
    return this.http.post<IrrigationExecution>(this.url + '/plans/' + encodeURIComponent(id) + '/complete', execution);
  }

  executions(parcel: string, page: number) {
    return this.list<IrrigationExecution>(parcel, 'executions', page);
  }

  recalculations(parcel: string, page: number) {
    return this.list<RecalculationAttempt>(parcel, 'recalculation/history', page);
  }

  settings(parcel: string) {
    return this.http.get<RecalculationSettings>(this.parcelPath(parcel, 'recalculation/settings'));
  }

  saveSettings(parcel: string, enabled: boolean, intervalHours: number) {
    return this.http.put<RecalculationSettings>(this.parcelPath(parcel, 'recalculation/settings'), {enabled, intervalHours});
  }

  private list<T>(parcel: string, resource: string, page: number, filters: Record<string, string> = {}) {
    return this.http.get<IrrigationPage<T>>(this.parcelPath(parcel, resource), {params: {page, size: 20, ...filters}});
  }

  private parcelPath(parcel: string, resource: string) {
    return this.url + '/parcels/' + encodeURIComponent(parcel) + '/' + resource;
  }
}
