import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, DestroyRef, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, finalize } from 'rxjs';
import { LocalizePipe } from '../../localize.pipe';
import { Parcel, ParcelApiService } from '../../parcel-api.service';
import { ParcelInsightsApi, ParcelWeather, extractCurrentWeather } from '../../parcel-insights-api.service';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-weather-live',
  imports: [DatePipe, DecimalPipe, LocalizePipe, RouterLink],
  templateUrl: './weather-live.component.html',
  styleUrl: './parcel-insights.scss',
})
export class WeatherLiveComponent {
  private readonly parcelsApi = inject(ParcelApiService);
  private readonly api = inject(ParcelInsightsApi);
  private readonly destroy = inject(DestroyRef);
  private request?: Subscription;

  readonly view = input.required<'summary' | 'forecast' | 'history'>();
  readonly title = computed(() => ({
    summary: 'Météo & Prévisions', forecast: 'Évolution météo', history: 'Historique météo',
  })[this.view()]);
  readonly parcels = signal<Parcel[]>([]);
  readonly parcel = signal<Parcel | undefined>(undefined);
  readonly weather = signal<ParcelWeather | null>(null);
  readonly loading = signal(true);
  readonly error = signal('');

  readonly currentConditions = computed(() => extractCurrentWeather(this.weather()));

  readonly days = computed(() => {
    const data = this.weather()?.data;
    if (!data) return [];
    const today = (this.currentConditions()?.time ?? new Date().toISOString()).slice(0, 10);
    const history = this.view() === 'history';
    if (data.daily?.time?.length) {
      return data.daily.time.map((day, index) => ({
        day,
        low: data.daily!.temperature_2m_min?.[index] ?? null,
        high: data.daily!.temperature_2m_max?.[index] ?? null,
        rain: data.daily!.precipitation_sum?.[index] ?? null,
        et0: data.daily!.et0_fao_evapotranspiration?.[index] ?? null,
      })).filter(row => history ? row.day < today : row.day >= today);
    }
    const hourly = data.hourly;
    if (!hourly?.time?.length) return [];
    const byDay = new Map<string, { temps: number[]; rain: number; hasRain: boolean; et0: number; hasEt0: boolean }>();
    hourly.time.forEach((timestamp, index) => {
      const day = timestamp.slice(0, 10);
      const entry = byDay.get(day) ?? { temps: [], rain: 0, hasRain: false, et0: 0, hasEt0: false };
      const temp = hourly.temperature_2m?.[index];
      if (typeof temp === 'number') entry.temps.push(temp);
      const rain = hourly.precipitation?.[index];
      if (typeof rain === 'number') { entry.rain += rain; entry.hasRain = true; }
      const et0 = hourly.et0_fao_evapotranspiration?.[index];
      if (typeof et0 === 'number') { entry.et0 += et0; entry.hasEt0 = true; }
      byDay.set(day, entry);
    });
    return Array.from(byDay.entries()).map(([day, entry]) => ({
      day,
      low: entry.temps.length ? Math.min(...entry.temps) : null,
      high: entry.temps.length ? Math.max(...entry.temps) : null,
      rain: entry.hasRain ? entry.rain : null,
      et0: entry.hasEt0 ? entry.et0 : null,
    })).filter(row => history ? row.day < today : row.day >= today);
  });

  constructor() { this.loadParcels(); }

  loadParcels() {
    this.loading.set(true);
    this.error.set('');
    this.parcelsApi.list().pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: parcels => {
        this.parcels.set(parcels);
        this.select((parcels.find(item => item.latitude !== null && item.longitude !== null) ?? parcels[0])?.id ?? '');
      },
      error: () => {
        this.error.set('Le chargement des parcelles a échoué.');
        this.loading.set(false);
      },
    });
  }

  select(id: string) {
    this.parcel.set(this.parcels().find(item => item.id === id));
    this.refresh();
  }

  refresh() {
    this.request?.unsubscribe();
    this.weather.set(null);
    this.error.set('');
    this.loading.set(false);
    const parcel = this.parcel();
    if (!parcel || parcel.latitude === null || parcel.longitude === null) return;
    this.loading.set(true);
    this.request = this.api.weather(parcel.id).pipe(takeUntilDestroyed(this.destroy),
      finalize(() => this.loading.set(false))).subscribe({
      next: response => this.weather.set(response),
      error: () => this.error.set('La météo est indisponible pour cette parcelle. Réessayez dans quelques instants.'),
    });
  }
}
