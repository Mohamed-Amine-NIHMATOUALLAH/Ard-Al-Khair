import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, Subject, switchMap, tap } from 'rxjs';

export interface CreatedReport { id: string; fileName: string }
export interface ReportMetadata extends CreatedReport {
  reportType: 'disease' | 'irrigation';
  createdAt: string;
  parcelName: string | null;
}
@Injectable({providedIn:'root'})
export class ReportApiService {
  private readonly http = inject(HttpClient);
  private readonly completed = new Subject<void>();
  readonly activity = this.completed.asObservable();
  list(): Observable<ReportMetadata[]> {
    return this.http.get<ReportMetadata[]>('/api/v1/history/reports');
  }
  create(type: 'disease'|'irrigation', content: unknown): Observable<CreatedReport> {
    return this.http.post<CreatedReport>(`/api/v1/history/reports/${type}`, JSON.stringify(content), {headers:{'Content-Type':'text/plain'}})
      .pipe(tap(() => this.completed.next()));
  }
  pdf(id: string): Observable<Blob> {
    return this.http.get(`/api/v1/history/reports/${encodeURIComponent(id)}`, {responseType:'blob'})
      .pipe(tap(blob => {
        if (blob.type.split(';')[0] !== 'application/pdf') throw new Error('Réponse PDF invalide');
        this.completed.next();
      }));
  }
  download(report: CreatedReport): Observable<Blob> {
    return this.pdf(report.id).pipe(tap(blob => {
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = report.fileName;
      a.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
    }));
  }
  createAndDownload(type: 'disease'|'irrigation', content: unknown): Observable<Blob> { return this.create(type,content).pipe(switchMap(report=>this.download(report))); }
}
