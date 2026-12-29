import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { Parcel, ParcelApiService } from '../../parcel-api.service';
import { Measurement, Sensor, SensorApiService, SensorInput } from '../../core/sensor-api.service';

@Component({
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './capteurs.component.html',
  styleUrl: './capteurs.component.scss'
})
export class CapteursComponent implements OnInit {
  private readonly api = inject(SensorApiService);
  private readonly parcelApi = inject(ParcelApiService);

  readonly sensors = signal<Sensor[]>([]);
  readonly parcels = signal<Parcel[]>([]);
  readonly measurements = signal<Record<string, Measurement[]>>({});
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly error = signal('');
  readonly notice = signal('');
  readonly demoMode = signal(false);
  readonly selectedId = signal<string | null>(null);
  readonly editingId = signal<string | null>(null);
  associationParcelId = '';
  form: SensorInput & {actif: boolean} = this.emptyForm();

  ngOnInit(): void { void this.refresh(); }

  private emptyForm(): SensorInput & {actif: boolean} {
    return {parcelleId: '', nom: '', type: 'SOIL_MOISTURE', unite: 'm3/m3', actif: true};
  }

  onTypeChange(): void {
    this.form.unite = this.form.type === 'SOIL_MOISTURE' ? 'm3/m3'
      : this.form.type === 'TEMPERATURE' ? '°C'
      : this.form.type === 'AIR_HUMIDITY' ? '%' : '';
  }

  async refresh(): Promise<void> {
    this.loading.set(true);
    this.error.set('');
    try {
      const [sensors, parcels] = await Promise.all([
        firstValueFrom(this.api.getAllSensors()),
        firstValueFrom(this.parcelApi.list())
      ]);
      this.sensors.set(sensors);
      this.parcels.set(parcels);
      const entries = await Promise.all(sensors.map(async sensor => {
        const values = await firstValueFrom(this.api.getMeasurements(sensor.id));
        return [sensor.id, values] as const;
      }));
      this.measurements.set(Object.fromEntries(entries));
      if (this.selectedId() && !sensors.some(sensor => sensor.id === this.selectedId())) this.selectedId.set(null);
    } catch {
      this.error.set('Impossible de charger les capteurs. Vérifiez la connexion puis réessayez.');
    } finally {
      this.loading.set(false);
    }
  }

  parcelName(id: string | null): string {
    if (!id) return 'Sans parcelle';
    return this.parcels().find(parcel => parcel.id === id)?.nom ?? 'Parcelle indisponible';
  }

  latest(sensor: Sensor): Measurement | undefined {
    return this.measurements()[sensor.id]?.[0];
  }

  status(sensor: Sensor): string {
    if (!sensor.actif) return 'Désactivé';
    const latest = this.latest(sensor);
    if (!latest) return 'Aucune mesure';
    return Date.now() - Date.parse(latest.mesureeLe) > 24 * 60 * 60 * 1000
      ? 'Mesure ancienne' : 'Mesure récente';
  }

  selected(): Sensor | undefined { return this.sensors().find(sensor => sensor.id === this.selectedId()); }
  select(sensor: Sensor): void {
    this.selectedId.set(sensor.id);
    this.associationParcelId = sensor.parcelleId ?? '';
  }

  beginCreate(): void {
    this.editingId.set(null);
    this.form = this.emptyForm();
  }

  beginEdit(sensor: Sensor): void {
    this.editingId.set(sensor.id);
    this.form = {parcelleId: sensor.parcelleId ?? '', nom: sensor.nom, type: sensor.type,
      unite: sensor.unite, actif: sensor.actif};
  }

  async save(): Promise<void> {
    const id = this.editingId();
    if (!id) return;
    if (!this.form.nom.trim() || !this.form.type.trim() || !this.form.unite.trim()
        || !this.form.parcelleId) {
      this.error.set('Renseignez la parcelle, le nom, le type et l’unité.');
      return;
    }
    this.saving.set(true);
    this.error.set('');
    this.notice.set('');
    try {
      const current = this.sensors().find(sensor => sensor.id === id);
      if (!current) throw new Error('Capteur introuvable');
      await firstValueFrom(this.api.updateSensor(id, {
        nom: this.form.nom.trim(), type: this.form.type.trim(), unite: this.form.unite.trim(),
        actif: this.form.actif, version: current.version
      }));
      this.notice.set('Capteur modifié et enregistré.');
      this.beginCreate();
      await this.refresh();
    } catch {
      this.error.set('Enregistrement impossible. Vérifiez les droits, la parcelle et la connexion.');
    } finally {
      this.saving.set(false);
    }
  }

  async remove(sensor: Sensor): Promise<void> {
    if (!window.confirm(`Supprimer « ${sensor.nom} » et son historique de mesures ?`)) return;
    this.error.set('');
    try {
      await firstValueFrom(this.api.deleteSensor(sensor.id));
      this.notice.set('Capteur supprimé.');
      await this.refresh();
    } catch {
      this.error.set('Suppression impossible. Réessayez après vérification de la connexion.');
    }
  }

  async saveAssociation(sensor: Sensor): Promise<void> {
    this.error.set('');
    try {
      await firstValueFrom(this.api.associateSensor(sensor.id, this.associationParcelId || null, sensor.version));
      this.notice.set(this.associationParcelId ? 'Capteur associé à la parcelle.' : 'Capteur désassocié.');
      await this.refresh();
    } catch {
      this.error.set('Association impossible. Vérifiez la parcelle et réessayez.');
    }
  }

  toggleDemo(): void {
    this.demoMode.update(value => !value);
    this.error.set('');
  }
}
