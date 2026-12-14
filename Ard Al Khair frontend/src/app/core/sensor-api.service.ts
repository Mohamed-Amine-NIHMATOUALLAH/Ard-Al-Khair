import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface Sensor {
  id: string;
  type: 'TEMPERATURE' | 'HUMIDITE' | 'PH' | 'NPK';
  nom: string;
  parcelId: string;
  actif: boolean;
  derniereMesure?: Date;
}

export interface Measurement {
  id: string;
  capteurId: string;
  valeur: number;
  unite: string;
  timestamp: Date;
}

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
    return this.http.get<Sensor[]>(`${this.apiUrl}?parcelId=${parcelId}`);
  }

  getMeasurements(sensorId: string, limit: number = 100): Observable<Measurement[]> {
    return this.http.get<Measurement[]>(`${this.apiUrl}/${sensorId}/measurements?limit=${limit}`);
  }

  createSensor(sensor: Partial<Sensor>): Observable<Sensor> {
    return this.http.post<Sensor>(this.apiUrl, sensor);
  }

  addMeasurement(sensorId: string, measurement: Partial<Measurement>): Observable<Measurement> {
    return this.http.post<Measurement>(`${this.apiUrl}/${sensorId}/measurements`, measurement);
  }
}
