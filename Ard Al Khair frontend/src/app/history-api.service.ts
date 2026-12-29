import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

export interface HistoryEvent {
  id: string;
  eventType: string;
  aggregateId?: string | null;
  eventId?: string | null;
  module?: string | null;
  action?: string | null;
  farmId?: string | null;
  parcelId?: string | null;
  status?: string | null;
  description?: string | null;
  payloadJson?: string | null;
  occurredAt: string;
}

export interface HistoryPage { content: HistoryEvent[]; totalElements: number; totalPages: number; number: number; size: number }

@Injectable({providedIn:'root'})
export class HistoryApiService {
  private readonly http = inject(HttpClient);

  list(filters: {eventType?: string; parcelId?: string; page?: number; size?: number;
    search?: string; from?: string; to?: string; diagnosticOnly?: boolean} = {}): Observable<HistoryPage> {
    let params = new HttpParams().set('page', filters.page ?? 0).set('size', filters.size ?? 50);
    if (filters.eventType) params = params.set('eventType', filters.eventType);
    if (filters.parcelId && filters.parcelId !== 'Toutes') params = params.set('parcelId', filters.parcelId);
    if (filters.search) params = params.set('search', filters.search);
    if (filters.from) params = params.set('from', filters.from);
    if (filters.to) params = params.set('to', filters.to);
    if (filters.diagnosticOnly) params = params.set('diagnosticOnly', true);
    return this.http.get<HistoryPage>('/api/v1/history', {params});
  }

  detail(id: string): Observable<HistoryEvent> {
    return this.http.get<HistoryEvent>('/api/v1/history/' + encodeURIComponent(id));
  }
}
