import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, Subject, tap } from 'rxjs';
import { Parcel, ParcelApiService } from './parcel-api.service';

export interface DiseasePredictionItem { classe: string; culture: string; maladie: string; score: number }
export interface DiseasePrediction {
  id: string;
  modelVersion: string;
  culture: string | null;
  parcelId: string | null;
  parcelName: string | null;
  result: string | DiseaseResult;
  createdAt: string;
  imageUrl: string;
  humanDecision: 'CONFIRMED' | 'REJECTED' | null;
  humanNote: string | null;
  humanConfirmedAt: string | null;
  humanClass: string | null;
  reviewEmail: string | null;
  owner: boolean;
  canReview: boolean;
}
export interface DiseaseResult {
  statut: string;
  culture?: string;
  resultat_principal?: DiseasePredictionItem;
  resultats_secondaires: DiseasePredictionItem[];
  score?: number;
  abstention: boolean;
  motif_abstention?: string;
  score_calibre?: boolean;
  version_modele: string;
  verification_humaine_requise: boolean;
  diagnostic_confirme: boolean;
  message: string;
}
export type DiagnosticParcel = Pick<Parcel, 'id' | 'nom'>;
const endpoint = '/api/v1/disease/predictions';

@Injectable({providedIn:'root'})
export class DiseaseApiService {
  private readonly http = inject(HttpClient);
  private readonly parcelApi = inject(ParcelApiService);
  private readonly changed = new Subject<void>();
  readonly activity = this.changed.asObservable();

  predict(image: File, parcelId: string, culture?: string): Observable<DiseasePrediction> {
    const form = new FormData();
    form.append('image', image);
    form.append('parcelId', parcelId);
    if (culture) form.append('culture', culture);
    return this.http.post<DiseasePrediction>(endpoint, form).pipe(tap({
      next: () => this.changed.next(),
      error: () => this.changed.next()
    }));
  }

  history(assigned = false): Observable<DiseasePrediction[]> {
    return this.http.get<DiseasePrediction[]>(endpoint, {params: {assigned}});
  }

  diagnostic(id: string): Observable<DiseasePrediction> {
    return this.http.get<DiseasePrediction>(endpoint + '/' + encodeURIComponent(id));
  }

  image(id: string): Observable<Blob> {
    return this.http.get(endpoint + '/' + encodeURIComponent(id) + '/image', {responseType:'blob'});
  }

  parcels(): Observable<DiagnosticParcel[]> {
    return this.parcelApi.list();
  }

  createParcel(nom: string, localisation: string, superficieHectares: number): Observable<DiagnosticParcel> {
    return this.parcelApi.create({nom, localisation, superficieHectares, latitude:null, longitude:null});
  }

  assign(id: string, email: string): Observable<DiseasePrediction> {
    return this.http.put<DiseasePrediction>(endpoint + '/' + encodeURIComponent(id) + '/review-assignment', {email});
  }

  confirm(id: string, confirmed: boolean, classification: string, note: string): Observable<DiseasePrediction> {
    return this.http.patch<DiseasePrediction>(endpoint + '/' + encodeURIComponent(id) + '/human-confirmation',
      {confirmed, classification, note}).pipe(tap(() => this.changed.next()));
  }
}
