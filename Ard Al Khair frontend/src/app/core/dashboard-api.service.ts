import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface DashboardStats {
  totalFarms: number;
  totalParcels: number;
  totalCrops: number;
  totalArea: number;
  parcelHealthStats: {
    healthy: number;
    warning: number;
    risk: number;
  };
  recentActivities: Array<{
    type: string;
    description: string;
    status: string;
    timestamp: string;
    route: string;
  }>;
  weatherData: {
    temperature: string;
    humidity: string;
    wind: string;
    rain: string;
    forecast: Array<{
      day: string;
      icon: string;
      temperature: string;
    }>;
  };
  aiModels: Array<{
    name: string;
    result: string;
    confidence: string;
    icon: string;
    route: string;
  }>;
}

@Injectable({ providedIn: 'root' })
export class DashboardApiService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = '/api/v1/dashboard';

  getDashboardData(): Observable<DashboardStats> {
    return this.http.get<DashboardStats>(`${this.apiUrl}/stats`);
  }

  getTemperatureHistory(days: number): Observable<number[]> {
    return this.http.get<number[]>(`${this.apiUrl}/temperature-history?days=${days}`);
  }
}
