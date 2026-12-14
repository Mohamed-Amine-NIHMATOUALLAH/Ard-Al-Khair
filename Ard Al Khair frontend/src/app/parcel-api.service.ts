import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

export interface ParcelInput {
  nom: string;
  localisation: string;
  superficieHectares: number;
  latitude: number | null;
  longitude: number | null;
}

export interface Parcel extends ParcelInput {
  id: string;
  version: number;
  creeLe: string;
  modifieLe: string;
}

@Injectable({providedIn: 'root'})
export class ParcelApiService {
  private readonly http = inject(HttpClient);
  private readonly url = '/api/v1/parcels';

  list() { return this.http.get<Parcel[]>(this.url); }

  get(id: string) { return this.http.get<Parcel>(this.url + '/' + encodeURIComponent(id)); }

  create(parcel: ParcelInput) { return this.http.post<Parcel>(this.url, parcel); }

  update(id: string, parcel: ParcelInput, version: number) {
    return this.http.put<Parcel>(this.url + '/' + encodeURIComponent(id), {...parcel, version});
  }

  remove(id: string) { return this.http.delete<void>(this.url + '/' + encodeURIComponent(id)); }
}
