import { Injectable, computed, inject, signal } from '@angular/core';
import { IrrigationEstimationService } from './irrigation-estimation.service';

export type DemoPlanStatus = 'PLANNED' | 'COMPLETED' | 'POSTPONED' | 'CANCELLED';

export interface DemoParcel {
  id: string;
  name: string;
  area: number | null;
  crop: string;
  cropStage: string | null;
  soilType: string | null;
  latitude: number | null;
  longitude: number | null;
  kc: number | null;
  irrigationEfficiency: number | null;
  rootDepthM: number | null;
  fieldCapacity: number | null;
  wiltingPoint: number | null;
  depletionFraction: number | null;
}

export interface DemoForecast {
  date: string;
  et0: number;
  kc: number;
  etc: number;
  precipitation: number;
  netNeed: number;
  volume: number;
}

export interface DemoAnalysis {
  parcelId: string;
  parcelName: string;
  crop: string;
  area: number;
  period: string;
  mode: 'ESTIMATED';
  confidence: 'ESTIMATION';
  methodology: string;
  summary: string;
  recommendation: string;
  avgEt0: number;
  avgKc: number;
  avgEtc: number;
  totalPrecipitation: number;
  totalNetNeed: number;
  totalVolume: number;
  forecast: DemoForecast[];
  assumptions: string[];
  recommendations: string[];
  adjustmentPercent: number;
  calculatedAt: string;
}

export interface DemoPlanning {
  id: string;
  parcelId: string;
  parcelName: string;
  crop: string;
  date: string;
  time: string;
  estimatedVolumeM3: number;
  actualVolumeM3: number | null;
  durationMinutes: number;
  status: DemoPlanStatus;
  notes: string;
  createdAt: string;
  modifiedAt: string | null;
  completedAt: string | null;
}

export interface DemoPlanningInput {
  parcelId: string;
  date: string;
  time: string;
  estimatedVolumeM3: number;
  durationMinutes: number;
  notes: string;
}

export interface DemoHistoryFilter {
  parcelId: string;
  status: DemoPlanStatus | 'ALL';
  from: string;
  to: string;
}

@Injectable({ providedIn: 'root' })
export class IrrigationDemoService {
  private readonly estimation = inject(IrrigationEstimationService);
  private readonly modeStorageKey = 'ard-irrigation-demo-mode';
  private readonly planStorageKey = 'ard-irrigation-demo-plans';
  private planSequence = 0;

  readonly demoMode = signal(this.readMode());
  readonly parcels: readonly DemoParcel[] = [
    {
      id: 'demo-tomato',
      name: 'Parcelle Nord',
      area: null,
      crop: 'Tomates',
      cropStage: null,
      soilType: null,
      latitude: null,
      longitude: null,
      kc: null,
      irrigationEfficiency: null,
      rootDepthM: null,
      fieldCapacity: null,
      wiltingPoint: null,
      depletionFraction: null,
    },
    {
      id: 'demo-wheat',
      name: 'Parcelle Sud',
      area: null,
      crop: 'Blé',
      cropStage: null,
      soilType: null,
      latitude: null,
      longitude: null,
      kc: null,
      irrigationEfficiency: null,
      rootDepthM: null,
      fieldCapacity: null,
      wiltingPoint: null,
      depletionFraction: null,
    },
    {
      id: 'demo-olive',
      name: 'Oliveraie Est',
      area: null,
      crop: 'Oliviers',
      cropStage: null,
      soilType: null,
      latitude: null,
      longitude: null,
      kc: null,
      irrigationEfficiency: null,
      rootDepthM: null,
      fieldCapacity: null,
      wiltingPoint: null,
      depletionFraction: null,
    },
  ];

  readonly selectedParcelId = signal(this.readSelectedParcel());
  readonly analysis = signal<DemoAnalysis | null>(null);
  readonly previousAnalysis = signal<DemoAnalysis | null>(null);
  readonly adjustmentPercent = signal(0);
  readonly plans = signal(this.readPlans());
  readonly statistics = computed(() => {
    const plans = this.plans();
    const planned = plans.filter(plan => plan.status === 'PLANNED' || plan.status === 'POSTPONED');
    const completed = plans.filter(plan => plan.status === 'COMPLETED');
    const next = [...planned].sort((a, b) =>
      `${a.date}T${a.time}`.localeCompare(`${b.date}T${b.time}`))[0] ?? null;
    return {
      plannedCount: planned.length,
      completedCount: completed.length,
      cancelledCount: plans.filter(plan => plan.status === 'CANCELLED').length,
      plannedVolumeM3: this.round(planned.reduce((sum, plan) => sum + plan.estimatedVolumeM3, 0), 1),
      completedEstimatedVolumeM3: this.round(completed.reduce((sum, plan) => sum + plan.estimatedVolumeM3, 0), 1),
      completedActualVolumeM3: this.round(completed.reduce((sum, plan) => sum + (plan.actualVolumeM3 ?? 0), 0), 1),
      nextPlan: next,
    };
  });

  setDemoMode(enabled: boolean): void {
    this.demoMode.set(enabled);
    this.writeStorage(this.modeStorageKey, String(enabled));
  }

  getParcel(id: string): DemoParcel | undefined {
    return this.parcels.find(parcel => parcel.id === id);
  }

  selectParcel(id: string): void {
    if (!this.getParcel(id)) throw new Error('Choisissez une parcelle de scénario valide.');
    this.selectedParcelId.set(id);
    this.analysis.set(null);
    this.previousAnalysis.set(null);
    this.adjustmentPercent.set(0);
    this.writeStorage('ard-irrigation-demo-parcel', id);
  }

  saveAnalysis(next: DemoAnalysis, previous: DemoAnalysis | null): void {
    this.previousAnalysis.set(previous);
    this.analysis.set(next);
  }

  generateAnalysis(parcelId: string, adjustmentPercent = 0): DemoAnalysis {
    const parcel = this.getParcel(parcelId);
    if (!parcel) throw new Error('Choisissez une parcelle de scénario valide.');
    return this.estimation.estimate({
      parcelId: parcel.id,
      parcelName: parcel.name,
      crop: parcel.crop,
      areaHa: parcel.area,
      kc: parcel.kc,
      irrigationEfficiency: parcel.irrigationEfficiency,
      growthStage: parcel.cropStage,
      adjustmentPercent,
    });
  }

  getPlans(parcelId = ''): DemoPlanning[] {
    return [...this.plans()]
      .filter(plan => !parcelId || plan.parcelId === parcelId)
      .sort((a, b) => `${a.date}T${a.time}`.localeCompare(`${b.date}T${b.time}`));
  }

  getHistory(filter: DemoHistoryFilter): DemoPlanning[] {
    return this.getPlans(filter.parcelId).filter(plan =>
      (filter.status === 'ALL' || plan.status === filter.status)
      && (!filter.from || plan.date >= filter.from)
      && (!filter.to || plan.date <= filter.to));
  }

  addPlanning(input: DemoPlanningInput): DemoPlanning {
    this.validatePlan(input);
    const parcel = this.getParcel(input.parcelId);
    if (!parcel) throw new Error('La parcelle sélectionnée est introuvable.');
    const now = new Date().toISOString();
    const plan: DemoPlanning = {
      id: globalThis.crypto?.randomUUID?.() ?? `demo-${Date.now()}-${++this.planSequence}`,
      parcelId: parcel.id,
      parcelName: parcel.name,
      crop: parcel.crop,
      date: input.date,
      time: input.time,
      estimatedVolumeM3: this.round(input.estimatedVolumeM3, 1),
      actualVolumeM3: null,
      durationMinutes: Math.round(input.durationMinutes),
      status: 'PLANNED',
      notes: input.notes.trim(),
      createdAt: now,
      modifiedAt: null,
      completedAt: null,
    };
    this.updatePlans(plans => [plan, ...plans]);
    return plan;
  }

  updatePlanning(id: string, input: DemoPlanningInput): void {
    this.validatePlan(input);
    const parcel = this.getParcel(input.parcelId);
    if (!parcel) throw new Error('La parcelle sélectionnée est introuvable.');
    if (!this.plans().some(plan => plan.id === id && ['PLANNED', 'POSTPONED'].includes(plan.status))) {
      throw new Error('Seuls les programmes encore planifiés peuvent être modifiés.');
    }
    this.updatePlans(plans => plans.map(plan => plan.id !== id ? plan : {
      ...plan,
      parcelId: parcel.id,
      parcelName: parcel.name,
      crop: parcel.crop,
      date: input.date,
      time: input.time,
      estimatedVolumeM3: this.round(input.estimatedVolumeM3, 1),
      durationMinutes: Math.round(input.durationMinutes),
      notes: input.notes.trim(),
      status: 'PLANNED',
      modifiedAt: new Date().toISOString(),
    }));
  }

  markAsCompleted(id: string, actualVolumeM3: number): void {
    if (!Number.isFinite(actualVolumeM3) || actualVolumeM3 < 0) {
      throw new Error('Le volume réellement enregistré doit être un nombre positif ou nul.');
    }
    this.changeStatus(id, ['PLANNED', 'POSTPONED'], plan => ({
      ...plan,
      status: 'COMPLETED',
      actualVolumeM3: this.round(actualVolumeM3, 1),
      completedAt: new Date().toISOString(),
    }));
  }

  markAsPostponed(id: string, newDate: string): void {
    if (!this.isDate(newDate) || newDate < this.localDate(new Date())) {
      throw new Error('La nouvelle date doit être aujourd’hui ou ultérieure.');
    }
    this.changeStatus(id, ['PLANNED', 'POSTPONED'], plan => ({
      ...plan,
      date: newDate,
      status: 'POSTPONED',
    }));
  }

  markAsCancelled(id: string): void {
    this.changeStatus(id, ['PLANNED', 'POSTPONED'], plan => ({ ...plan, status: 'CANCELLED' }));
  }

  private validatePlan(input: DemoPlanningInput): void {
    if (!this.getParcel(input.parcelId)) throw new Error('Sélectionnez une parcelle.');
    if (!this.isDate(input.date) || input.date < this.localDate(new Date())) {
      throw new Error('La date du programme doit être aujourd’hui ou ultérieure.');
    }
    if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(input.time)) throw new Error('Saisissez une heure valide.');
    if (!Number.isFinite(input.estimatedVolumeM3) || input.estimatedVolumeM3 <= 0) {
      throw new Error('Le volume estimé doit être supérieur à zéro.');
    }
    if (!Number.isFinite(input.durationMinutes) || input.durationMinutes <= 0) {
      throw new Error('La durée estimée doit être supérieure à zéro.');
    }
  }

  private changeStatus(
    id: string,
    allowed: DemoPlanStatus[],
    change: (plan: DemoPlanning) => DemoPlanning,
  ): void {
    if (!this.plans().some(plan => plan.id === id && allowed.includes(plan.status))) {
      throw new Error('Cette opération n’est plus modifiable.');
    }
    this.updatePlans(plans => plans.map(plan => plan.id === id
      ? { ...change(plan), modifiedAt: new Date().toISOString() }
      : plan));
  }

  private updatePlans(change: (plans: DemoPlanning[]) => DemoPlanning[]): void {
    this.plans.update(plans => {
      const updated = change(plans);
      this.writeStorage(this.planStorageKey, JSON.stringify(updated));
      return updated;
    });
  }

  private readMode(): boolean {
    try {
      return typeof localStorage !== 'undefined' && localStorage.getItem(this.modeStorageKey) === 'true';
    } catch (error) {
      console.warn('Le mode démonstration ne peut pas être lu depuis le stockage local.', error);
      return false;
    }
  }

  private readSelectedParcel(): string {
    try {
      if (typeof localStorage === 'undefined') return this.parcels[0]?.id ?? '';
      const saved = localStorage.getItem('ard-irrigation-demo-parcel');
      return this.getParcel(saved ?? '') ? saved! : this.parcels[0]?.id ?? '';
    } catch (error) {
      console.warn('La parcelle de démonstration ne peut pas être lue depuis le stockage local.', error);
      return this.parcels[0]?.id ?? '';
    }
  }

  private readPlans(): DemoPlanning[] {
    if (typeof localStorage === 'undefined') return [];
    try {
      const stored = localStorage.getItem(this.planStorageKey);
      if (!stored) return [];
      const plans: unknown = JSON.parse(stored);
      if (Array.isArray(plans) && plans.every(plan => this.isDemoPlan(plan))) {
        return plans.filter(plan => !plan.id.startsWith('seed-'));
      }
      console.warn('Le registre local des irrigations contient des données non conformes; il est ignoré.');
    } catch (error) {
      console.warn('Le registre local des irrigations est illisible; il est ignoré.', error);
    }
    return [];
  }

  private isDemoPlan(value: unknown): value is DemoPlanning {
    if (!value || typeof value !== 'object') return false;
    const plan = value as Partial<DemoPlanning>;
    return typeof plan.id === 'string'
      && typeof plan.parcelId === 'string'
      && !!this.getParcel(plan.parcelId)
      && typeof plan.date === 'string' && this.isDate(plan.date)
      && typeof plan.time === 'string' && /^([01]\d|2[0-3]):[0-5]\d$/.test(plan.time)
      && typeof plan.estimatedVolumeM3 === 'number' && Number.isFinite(plan.estimatedVolumeM3)
      && (plan.actualVolumeM3 === null || (typeof plan.actualVolumeM3 === 'number' && Number.isFinite(plan.actualVolumeM3)))
      && typeof plan.durationMinutes === 'number' && Number.isFinite(plan.durationMinutes)
      && ['PLANNED', 'COMPLETED', 'POSTPONED', 'CANCELLED'].includes(plan.status ?? '')
      && typeof plan.parcelName === 'string' && typeof plan.crop === 'string'
      && typeof plan.createdAt === 'string';
  }

  private writeStorage(key: string, value: string): void {
    try {
      if (typeof localStorage !== 'undefined') localStorage.setItem(key, value);
    } catch (error) {
      console.warn('Le stockage local de démonstration est indisponible.', error);
    }
  }

  private isDate(value: string): boolean {
    if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
    const parsed = new Date(`${value}T00:00:00`);
    return !Number.isNaN(parsed.getTime()) && this.localDate(parsed) === value;
  }

  private localDate(date: Date): string {
    const year = date.getFullYear();
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
  }

  private dateOffset(date: string, days: number): string {
    const [year, month, day] = date.split('-').map(Number);
    const value = new Date(year, month - 1, day + days);
    return this.localDate(value);
  }

  private round(value: number, digits: number): number {
    const factor = 10 ** digits;
    return Math.round(value * factor) / factor;
  }
}
