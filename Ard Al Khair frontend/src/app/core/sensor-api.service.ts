import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';

export interface Sensor {
  id: string;
  type: string;
  unite: string;
  nom: string;
  parcelleId: string | null;
  actif: boolean;
  creeLe: string;
  modifieLe: string;
  version: number;
}

export interface Measurement {
  id: string;
  capteurId: string;
  valeur: number;
  mesureeLe: string;
  creeeLe: string;
}

export interface SensorInput { parcelleId: string; nom: string; type: string; unite: string; }
export type SensorUpdate = Pick<Sensor, 'nom' | 'type' | 'unite' | 'actif' | 'version'>;

@Injectable({ providedIn: 'root' })
export class SensorApiService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = '/api/v1/sensors';

  getAllSensors(): Observable<Sensor[]> {
    return this.http.get<Sensor[]>(this.apiUrl);
  }

  getSensorById(id: string): Observable<Sensor> {
    return this.http.get<Sensor>(`${this.apiUrl}/${id}`);
  }

  getSensorsByParcel(parcelId: string): Observable<Sensor[]> {
    return this.getAllSensors().pipe(map(sensors => sensors.filter(sensor => sensor.parcelleId === parcelId)));
  }

  getMeasurements(sensorId: string): Observable<Measurement[]> {
    return this.http.get<Measurement[]>(`${this.apiUrl}/${sensorId}/measurements`);
  }

  createSensor(sensor: SensorInput): Observable<Sensor> {
    return this.http.post<Sensor>(this.apiUrl, sensor);
  }

  updateSensor(id: string, sensor: SensorUpdate): Observable<Sensor> {
    return this.http.put<Sensor>(`${this.apiUrl}/${encodeURIComponent(id)}`, sensor);
  }

  associateSensor(id: string, parcelleId: string | null, version: number): Observable<Sensor> {
    return this.http.patch<Sensor>(`${this.apiUrl}/${encodeURIComponent(id)}/association`, {parcelleId, version});
  }

  deleteSensor(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${encodeURIComponent(id)}`);
  }

  addMeasurement(sensorId: string, measurement: Pick<Measurement, 'valeur' | 'mesureeLe'>): Observable<Measurement> {
    return this.http.post<Measurement>(`${this.apiUrl}/${encodeURIComponent(sensorId)}/measurements`, measurement);
  }
}
