import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { Parcel, ParcelApiService } from '../../parcel-api.service';
import { Measurement, Sensor, SensorApiService } from '../../core/sensor-api.service';

@Component({
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './supervision.component.html',
  styleUrl: '../capteurs/capteurs.component.scss'
})
export class SupervisionComponent implements OnInit {
  private readonly api = inject(SensorApiService);
  private readonly parcelsApi = inject(ParcelApiService);
  readonly sensors = signal<Sensor[]>([]);
  readonly parcels = signal<Parcel[]>([]);
  readonly measurements = signal<Record<string, Measurement[]>>({});
  readonly loading = signal(true);
  readonly error = signal('');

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
      this.measurements.set(Object.fromEntries(await Promise.all(sensors.map(async sensor => [
        sensor.id, await firstValueFrom(this.api.getMeasurements(sensor.id))
      ] as const))));
    } catch {
      this.error.set('Supervision indisponible. Réessayez après vérification de la connexion.');
    } finally {
      this.loading.set(false);
    }
  }

  latest(sensor: Sensor): Measurement | undefined { return this.measurements()[sensor.id]?.[0]; }
  parcelName(sensor: Sensor): string {
    return this.parcels().find(parcel => parcel.id === sensor.parcelleId)?.nom ?? 'Parcelle indisponible';
  }
  stale(sensor: Sensor): boolean {
    const latest = this.latest(sensor);
    return !latest || Date.now() - Date.parse(latest.mesureeLe) > 24 * 60 * 60 * 1000;
  }
  staleCount(): number { return this.sensors().filter(sensor => sensor.actif && this.stale(sensor)).length; }
  activeCount(): number { return this.sensors().filter(sensor => sensor.actif).length; }
  measurementCount(): number {
    return Object.values(this.measurements()).reduce((total, values) => total + values.length, 0);
  }
}
