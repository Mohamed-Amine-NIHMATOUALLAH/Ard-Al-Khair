import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';

interface Candidate {
  id: string;
  culture: string;
  rang?: number;
  nombre_criteres_favorables: number;
  contraintes: string[];
}

export interface CropRecord {
  createdAt: string;
  result: {
    version: string;
    statut: 'classement_indicatif' | 'aucun_candidat_selon_criteres' | 'donnees_insuffisantes';
    cultures_recommandees: Candidate[];
    cultures_ecartees: Candidate[];
    informations_manquantes: string[];
    limites: string[];
  };
}

export interface CurrentWeatherConditions {
  time: string;
  temperature_2m: number | null;
  relative_humidity_2m: number | null;
  precipitation: number | null;
  wind_speed_10m: number | null;
}

export function extractCurrentWeather(weather: ParcelWeather | null): CurrentWeatherConditions | null {
  const data = weather?.data;
  if (!data) return null;
  if (data.current) return data.current;
  const hourly = data.hourly;
  if (!hourly?.time?.length) return null;
  const nowIso = new Date().toISOString().slice(0, 13);
  let idx = hourly.time.findIndex(t => t.startsWith(nowIso));
  if (idx < 0) idx = 0;
  const windMs = hourly.wind_speed_10m?.[idx] ?? null;
  return {
    time: hourly.time[idx],
    temperature_2m: hourly.temperature_2m?.[idx] ?? null,
    relative_humidity_2m: hourly.relative_humidity_2m?.[idx] ?? null,
    precipitation: hourly.precipitation?.[idx] ?? null,
    wind_speed_10m: windMs === null ? null : Math.round(windMs * 3.6 * 10) / 10,
  };
}

export interface ParcelWeather {
  source: string;
  retrievedAt: string;
  data: {
    timezone: string;
    current?: {
      time: string;
      temperature_2m: number | null;
      relative_humidity_2m: number | null;
      precipitation: number | null;
      wind_speed_10m: number | null;
    };
    daily?: {
      time: string[];
      temperature_2m_min: (number | null)[];
      temperature_2m_max: (number | null)[];
      precipitation_sum: (number | null)[];
      et0_fao_evapotranspiration: (number | null)[];
    };
    hourly?: {
      time: string[];
      temperature_2m?: (number | null)[];
      relative_humidity_2m?: (number | null)[];
      precipitation?: (number | null)[];
      wind_speed_10m?: (number | null)[];
      et0_fao_evapotranspiration?: (number | null)[];
    };
  };
}

@Injectable({providedIn: 'root'})
export class ParcelInsightsApi {
  private readonly http = inject(HttpClient);

  weather(id: string) {
    return this.http.get<ParcelWeather>(this.path(id, 'weather'));
  }

  recommendations(id: string) {
    return this.http.get<CropRecord[]>(this.path(id, 'crop-recommendations'));
  }

  evaluate(id: string, form: {parcelleAuMaroc: boolean; climat: object; sol: object; eau: object}) {
    return this.http.post<CropRecord>(this.path(id, 'crop-recommendations'), form);
  }

  private path(id: string, resource: string) {
    return '/api/v1/parcels/' + encodeURIComponent(id) + '/' + resource;
  }
}
