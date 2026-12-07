import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { PARCEL_API_BASE_URL, ParcelDto, ParcelRequest } from './parcel-api.config';

@Injectable({ providedIn: 'root' })
export class ParcelApiService {
  private readonly http = inject(HttpClient);
  list(): Observable<ParcelDto[]> { return this.http.get<ParcelDto[]>(`${PARCEL_API_BASE_URL}/parcels`); }
  create(request: ParcelRequest): Observable<ParcelDto> {
    return this.http.post<ParcelDto>(`${PARCEL_API_BASE_URL}/parcels`, request);
  }
  update(id: string, version: number, request: ParcelRequest): Observable<ParcelDto> {
    return this.http.put<ParcelDto>(`${PARCEL_API_BASE_URL}/parcels/${id}`, {...request, version});
  }
  remove(id: string): Observable<void> {
    return this.http.delete<void>(`${PARCEL_API_BASE_URL}/parcels/${id}`);
  }
}
