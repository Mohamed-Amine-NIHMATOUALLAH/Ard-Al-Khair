import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Parcel, ParcelApiService } from '../../parcel-api.service';
import { Measurement, Sensor, SensorApiService } from '../../core/sensor-api.service';

interface Reading { sensor: Sensor; measurement: Measurement; }

@Component({
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './mesures.component.html',
  styleUrl: '../capteurs/capteurs.component.scss'
})
export class MesuresComponent implements OnInit {
  private readonly api = inject(SensorApiService);
  private readonly parcelsApi = inject(ParcelApiService);
  readonly sensors = signal<Sensor[]>([]);
  readonly parcels = signal<Parcel[]>([]);
  readonly readings = signal<Reading[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly parcelFilter = signal('');
  readonly sensorFilter = signal('');
  readonly page = signal(1);
  readonly pageSize = 20;
  readonly filtered = computed(() => this.readings().filter(row =>
    (!this.parcelFilter() || row.sensor.parcelleId === this.parcelFilter())
    && (!this.sensorFilter() || row.sensor.id === this.sensorFilter())));
  readonly totalPages = computed(() => Math.max(1, Math.ceil(this.filtered().length / this.pageSize)));
  readonly visible = computed(() => this.filtered().slice((this.page() - 1) * this.pageSize, this.page() * this.pageSize));

  ngOnInit(): void { void this.refresh(); }

  async refresh(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const [sensors, parcels] = await Promise.all([
        firstValueFrom(this.api.getAllSensors()), firstValueFrom(this.parcelsApi.list())
      ]);
      this.sensors.set(sensors);
      this.parcels.set(parcels);
      const readings = (await Promise.all(sensors.map(async sensor =>
        (await firstValueFrom(this.api.getMeasurements(sensor.id))).map(measurement => ({sensor, measurement}))
      ))).flat();
      this.readings.set(readings.sort((a, b) => Date.parse(b.measurement.mesureeLe) - Date.parse(a.measurement.mesureeLe)));
      this.page.set(1);
    } catch {
      this.error.set('Impossible de charger les mesures. Réessayez après vérification de la connexion.');
    } finally {
      this.loading.set(false);
    }
  }

  parcelName(id: string | null): string {
    if (!id) return 'Sans parcelle';
    return this.parcels().find(parcel => parcel.id === id)?.nom ?? 'Parcelle indisponible';
  }

  filterChanged(): void { this.page.set(1); }
  previous(): void { this.page.update(page => Math.max(1, page - 1)); }
  next(): void { this.page.update(page => Math.min(this.totalPages(), page + 1)); }
}
