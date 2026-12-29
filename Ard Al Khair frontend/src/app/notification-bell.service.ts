import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { EMPTY, Subject, catchError, forkJoin, merge, of, startWith, switchMap, timer } from 'rxjs';
import { OidcAuthService } from './oidc-auth.service';
import { ReportApiService } from './report-api.service';
import { DiseaseApiService } from './disease-api.service';

interface ApiNotification {
  id: string;
  titreKey: string;
  messageKey: string;
  typeNotification: string;
  statut: 'NON_LUE' | 'LUE' | 'ARCHIVEE';
  dateCreation: string;
  referenceObjet: string | null;
}

const endpoint = '/api/v1/notifications';
const reportId = /^[\da-f]{8}-(?:[\da-f]{4}-){3}[\da-f]{12}$/i;
const diagnostics: Record<string, [string, string]> = {
  'disease.prediction.created': ['Diagnostic des maladies', 'Votre diagnostic est disponible.'],
  'diagnostic.disease_prediction': ['Diagnostic IA terminé', 'Le résultat du modèle est disponible.'],
  'diagnostic.disease_detected': ['Maladie détectée', 'Consultez le résultat et la décision du conseiller dans le diagnostic.'],
  'diagnostic.disease_abstention': ['Abstention du modèle', 'Le modèle ne peut pas établir de diagnostic pour cette image.'],
  'diagnostic.disease_review_required': ['Validation humaine requise', 'Vous pouvez transmettre ce diagnostic à votre conseiller agricole.'],
  'diagnostic.disease_confirmed': ['Diagnostic confirmé', 'Votre conseiller a confirmé une hypothèse du diagnostic.'],
  'diagnostic.disease_rejected': ['Diagnostic rejeté', 'Votre conseiller a rejeté les hypothèses proposées.'],
  'diagnostic.disease_analysis_failed': ['Analyse de l’image échouée', 'Vous pouvez relancer l’analyse depuis la page Diagnostic.']
};

export function present(item: ApiNotification) {
  const {id, statut, dateCreation, referenceObjet, typeNotification} = item;
  const base = {id, statut, dateCreation, report: null as string | null, diagnostic: null as string | null};
  const generated = item.titreKey === 'report.generated.title' && item.messageKey === 'report.generated.message';
  const downloaded = item.titreKey === 'report.downloaded.title' && item.messageKey === 'report.downloaded.message';
  if (generated || downloaded) {
    const irrigation = typeNotification === 'IRRIGATION';
    return {
      ...base,
      report: referenceObjet && reportId.test(referenceObjet) ? referenceObjet : null,
      title: generated
        ? (irrigation ? 'Rapport d’irrigation généré' : 'Rapport de diagnostic généré')
        : (irrigation ? 'Rapport d’irrigation téléchargé' : 'Rapport de diagnostic téléchargé'),
      message: generated
        ? (irrigation ? 'Votre rapport d’irrigation est disponible.' : 'Votre rapport d’analyse des maladies est disponible.')
        : 'Votre rapport PDF a été téléchargé.'
    };
  }
  const diagnostic = diagnostics[item.messageKey];
  if (typeNotification === 'DIAGNOSTIC' && diagnostic) {
    return {...base, title: diagnostic[0], message: diagnostic[1],
      diagnostic: referenceObjet && reportId.test(referenceObjet) ? referenceObjet : null};
  }
  const categories: Record<string,string> = {IRRIGATION:'Irrigation', DIAGNOSTIC:'Diagnostic', METEO:'Météo', CAPTEUR:'Capteurs', INTERVENTION:'Interventions'};
  return {...base, title: categories[typeNotification] ?? 'Notification', message: 'Une nouvelle information est disponible.'};
}

@Injectable()
export class NotificationBellService {
  private readonly http = inject(HttpClient);
  private readonly destroy = inject(DestroyRef);
  private readonly refresh = new Subject<void>();
  readonly auth = inject(OidcAuthService);
  readonly items = signal<ReturnType<typeof present>[]>([]);
  readonly unread = signal<number | null>(null);
  readonly loginRequired = signal(false);
  readonly error = signal('');
  readonly actionError = signal('');
  readonly page = signal(0);
  readonly total = signal(0);
  readonly pageSize = 10;
  readonly filterStatus = signal('');
  readonly filterType = signal('');
  readonly marking = signal(false);

  constructor() {
    // Le POST et le GET du PDF peuvent précéder le traitement du message RabbitMQ.
    const afterActivity = merge(inject(ReportApiService).activity, inject(DiseaseApiService).activity).pipe(
      switchMap(() => merge(of(0), timer(600), timer(1800), timer(4500), timer(9000)))
    );
    merge(this.refresh, afterActivity, timer(15000, 15000)).pipe(
      startWith(0),
      switchMap(() => {
        if (!this.auth.authenticated) {
          this.clear(true);
          return EMPTY;
        }
        const params: Record<string, string | number> = {page:this.page(), taille:this.pageSize};
        if (this.filterStatus()) params['statut'] = this.filterStatus();
        if (this.filterType()) params['type'] = this.filterType();
        return forkJoin({
          page: this.http.get<{notifications: ApiNotification[]; total: number}>(endpoint, {params}),
          unread: this.http.get<{count: number}>(endpoint + '/unread-count')
        }).pipe(catchError((err: HttpErrorResponse) => {
          this.clear(err.status === 401);
          if (err.status !== 401) this.error.set('Notifications indisponibles.');
          return EMPTY;
        }));
      }),
      takeUntilDestroyed()
    ).subscribe(({page, unread}) => {
      this.error.set('');
      this.loginRequired.set(false);
      this.items.set(page.notifications.map(present));
      this.unread.set(unread.count);
      this.total.set(page.total);
      if (this.page() > 0 && this.page() * this.pageSize >= page.total) {
        this.setPage(Math.max(0, Math.ceil(page.total / this.pageSize) - 1));
      }
    });
  }

  reload(): void {
    this.actionError.set('');
    this.refresh.next();
  }

  setFilter(kind: 'status' | 'type', value: string): void {
    if (kind === 'status') this.filterStatus.set(value);
    else this.filterType.set(value);
    this.setPage(0);
  }

  setPage(page: number): void {
    if (page < 0) return;
    this.page.set(page);
    this.reload();
  }

  markAllRead(): void {
    if (this.marking()) return;
    this.marking.set(true);
    this.http.patch(endpoint + '/read-all', {}).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: () => { this.marking.set(false); this.reload(); },
      error: (error: HttpErrorResponse) => {
        this.marking.set(false);
        if (error.status === 401) this.clear(true);
        else this.actionError.set('Impossible de marquer les notifications comme lues.');
      }
    });
  }

  markRead(id: string): void {
    this.http.patch<ApiNotification>(endpoint + '/' + encodeURIComponent(id) + '/read', {})
      .pipe(takeUntilDestroyed(this.destroy))
      .subscribe({
        next: () => this.reload(),
        error: (err: HttpErrorResponse) => {
          if (err.status === 401) this.clear(true);
          else this.actionError.set('Impossible de marquer cette notification comme lue.');
        }
      });
  }

  private clear(login: boolean): void {
    this.loginRequired.set(login);
    this.unread.set(null);
    this.items.set([]);
    this.total.set(0);
    this.error.set('');
    this.actionError.set('');
  }
}
