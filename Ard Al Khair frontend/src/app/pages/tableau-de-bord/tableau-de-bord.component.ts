import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { EMPTY, Observable, catchError, map, of, switchMap } from 'rxjs';
import { DashboardApiService, DashboardStats } from '../../core/dashboard-api.service';
import { Measurement, Sensor, SensorApiService } from '../../core/sensor-api.service';
import { DashboardLanguage } from '../../dashboard-language';
import { DiseaseApiService, DiseasePrediction, DiseaseResult } from '../../disease-api.service';
import { HistoryApiService, HistoryEvent } from '../../history-api.service';
import { ParcelApiService } from '../../parcel-api.service';
import { ParcelInsightsApi, ParcelWeather, extractCurrentWeather } from '../../parcel-insights-api.service';
import { WorkspaceStateService } from '../../workspace-state.service';

@Component({
  standalone: true,
  imports: [DatePipe, RouterLink],
  templateUrl: './tableau-de-bord.component.html',
  styleUrl: './tableau-de-bord.component.scss'
})
export class TableauDeBordComponent implements OnInit {
  readonly i18n = inject(DashboardLanguage);
  private readonly dashboard = inject(DashboardApiService);
  private readonly parcels = inject(ParcelApiService);
  private readonly insights = inject(ParcelInsightsApi);
  private readonly sensors = inject(SensorApiService);
  private readonly disease = inject(DiseaseApiService);
  private readonly history = inject(HistoryApiService);
  private readonly workspace=inject(WorkspaceStateService);

  readonly art = 'assets/images/dashboard/';
  readonly stats = signal<DashboardStats | null>(null);
  readonly weather = signal<ParcelWeather | null>(null);
  readonly currentWeather = computed(() => extractCurrentWeather(this.weather()));
  readonly weatherParcel = signal('');
  readonly diagnosis = signal<{prediction: DiseasePrediction; result: DiseaseResult} | null>(null);
  readonly activity = signal<HistoryEvent[] | null>(null);
  readonly recentActivity=computed(()=>[
    ...this.workspace.journal().map(item=>({id:item.id,description:item.description,occurredAt:item.occurredAt})),
    ...(this.activity()??[])
  ].sort((a,b)=>Date.parse(b.occurredAt)-Date.parse(a.occurredAt)).slice(0,5));
  readonly measurementSeries = signal<{sensor: Sensor; measurements: Measurement[]} | null>(null);
  readonly errors = signal<string[]>([]);

  t(key: string) { return this.i18n.text(key); }

  activityLabel(description?: string | null) {
    switch (description) {
      case 'REPORT_GENERATED': return 'Rapport généré';
      case 'REPORT_DOWNLOADED': return 'Rapport téléchargé';
      default: return description || 'Activité enregistrée';
    }
  }

  ngOnInit() {
    this.load('Statistiques', this.dashboard.getDashboardData(), value => this.stats.set(value));
    this.load('Météo', this.parcels.list().pipe(switchMap(parcels => {
      const parcel = parcels.find(item => item.latitude != null && item.longitude != null);
      this.weatherParcel.set(parcel?.nom ?? '');
      return parcel ? this.insights.weather(parcel.id) : of(null);
    })), value => this.weather.set(value));
    this.load('Mesures', this.sensors.getAllSensors().pipe(switchMap(sensors => {
      const sensor = sensors.find(item => item.actif);
      return sensor ? this.sensors.getMeasurements(sensor.id).pipe(map(measurements => ({
        sensor,
        measurements: [...measurements].sort((a, b) => Date.parse(a.mesureeLe) - Date.parse(b.mesureeLe)).slice(-7)
      }))) : of(null);
    })), value => this.measurementSeries.set(value));
    this.load('Diagnostic', this.disease.history(), predictions => {
      const prediction = [...predictions].sort((a, b) => Date.parse(b.createdAt) - Date.parse(a.createdAt))[0];
      if (!prediction) return;
      try {
        const result = typeof prediction.result === 'string' ? JSON.parse(prediction.result) as DiseaseResult : prediction.result;
        if (result) this.diagnosis.set({prediction, result});
      } catch {
        this.errors.update(errors => [...errors, 'Diagnostic']);
      }
    });
    this.load('Historique', this.history.list({size: 5}), value => this.activity.set(value.content));
  }

  private load<T>(label: string, source: Observable<T>, accept: (value: T) => void) {
    source.pipe(catchError(() => {
      this.errors.update(errors => [...errors, label]);
      return EMPTY;
    })).subscribe(accept);
  }
}
