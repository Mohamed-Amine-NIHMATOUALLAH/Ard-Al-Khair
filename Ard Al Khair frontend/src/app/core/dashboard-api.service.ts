import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';

export interface DashboardStats {
  totalParcelles: number;
  surfaceTotale: number;
  totalCapteurs: number;
  capteursActifs: number;
}

@Injectable({ providedIn: 'root' })
export class DashboardApiService {
  private readonly http = inject(HttpClient);

  getDashboardData() {
    return this.http.get<DashboardStats>('/api/v1/dashboard/stats');
  }
}
