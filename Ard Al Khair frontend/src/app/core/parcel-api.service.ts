import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface Parcel {
  id: string;
  nom: string;
  surface: number;
  culture?: string;
  etatSante: 'Saine' | 'À surveiller' | 'À risque';
  coordinates?: Array<[number, number]>;
  fermeId: string;
}

export interface ParcelDetails extends Parcel {
  humidite?: number;
  temperature?: number;
  ph?: number;
  azote?: number;
  phosphore?: number;
  potassium?: number;
  derniereAnalyse?: string;
}

@Injectable({ providedIn: 'root' })
export class ParcelApiService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = '/api/v1/parcels';

  getAllParcels(): Observable<Parcel[]> {
    return this.http.get<Parcel[]>(this.apiUrl);
  }

  getParcelById(id: string): Observable<ParcelDetails> {
    return this.http.get<ParcelDetails>(`${this.apiUrl}/${id}`);
  }

  getParcelsByFarm(farmId: string): Observable<Parcel[]> {
    return this.http.get<Parcel[]>(`${this.apiUrl}?farmId=${farmId}`);
  }

  createParcel(parcel: Partial<Parcel>): Observable<Parcel> {
    return this.http.post<Parcel>(this.apiUrl, parcel);
  }

  updateParcel(id: string, parcel: Partial<Parcel>): Observable<Parcel> {
    return this.http.put<Parcel>(`${this.apiUrl}/${id}`, parcel);
  }

  deleteParcel(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }
}
