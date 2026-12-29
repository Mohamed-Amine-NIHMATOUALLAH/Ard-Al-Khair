import { DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Subscription, finalize } from 'rxjs';
import { LocalizePipe } from '../../localize.pipe';
import { Parcel, ParcelApiService } from '../../parcel-api.service';
import { CropRecord, ParcelInsightsApi } from '../../parcel-insights-api.service';

@Component({
  imports: [FormsModule, DatePipe, LocalizePipe, RouterLink],
  templateUrl: './crop-recommendations.component.html',
  styleUrl: '../meteo/parcel-insights.scss',
})
export class CropRecommendationsComponent {
  private readonly parcelsApi = inject(ParcelApiService);
  private readonly api = inject(ParcelInsightsApi);
  private readonly destroy = inject(DestroyRef);
  private request?: Subscription;

  readonly parcels = signal<Parcel[]>([]);
  readonly parcel = signal<Parcel | undefined>(undefined);
  readonly records = signal<CropRecord[]>([]);
  readonly selected = signal<CropRecord | null>(null);
  readonly loadingParcels = signal(true);
  readonly loadingHistory = signal(false);
  readonly saving = signal(false);
  readonly error = signal('');
  readonly historyError = signal('');
  readonly statuses = {
    classement_indicatif: 'Classement indicatif',
    aucun_candidat_selon_criteres: 'Aucune culture ne satisfait les critères',
    donnees_insuffisantes: 'Données insuffisantes',
  };
  readonly criteria: Partial<Record<string, string>> = {
    ph: 'pH du sol', temperature: 'Température', duree_cycle: 'Durée du cycle',
    profondeur_exploitable: 'Profondeur exploitable', eau_sur_cycle: 'Eau efficace', drainage: 'Drainage',
  };

  draft = this.emptyDraft();

  constructor() { this.loadParcels(); }

  loadParcels() {
    this.loadingParcels.set(true);
    this.error.set('');
    this.parcelsApi.list().pipe(takeUntilDestroyed(this.destroy),
      finalize(() => this.loadingParcels.set(false))).subscribe({
      next: parcels => {
        this.parcels.set(parcels);
        this.select((parcels.find(item => item.latitude !== null && item.longitude !== null) ?? parcels[0])?.id ?? '');
      },
      error: () => this.error.set('Le chargement des parcelles a échoué.'),
    });
  }

  select(id: string) {
    this.parcel.set(this.parcels().find(item => item.id === id));
    this.draft = this.emptyDraft();
    this.records.set([]);
    this.selected.set(null);
    this.error.set('');
    this.loadHistory();
  }

  loadHistory() {
    this.request?.unsubscribe();
    this.historyError.set('');
    const id = this.parcel()?.id;
    if (!id) return;
    this.loadingHistory.set(true);
    this.request = this.api.recommendations(id).pipe(takeUntilDestroyed(this.destroy),
      finalize(() => this.loadingHistory.set(false))).subscribe({
      next: records => {
        this.records.set(records);
        this.selected.set(records[0] ?? null);
      },
      error: () => this.historyError.set('L’historique des recommandations est indisponible.'),
    });
  }

  evaluate() {
    const parcel = this.parcel();
    if (!parcel || this.saving() || parcel.latitude === null || parcel.longitude === null) return;
    const sources = [this.draft.climat.source, this.draft.sol.source, this.draft.eau.source];
    if (sources.some(source => !source.trim())) {
      this.error.set('Renseignez la provenance des trois ensembles de données.');
      return;
    }
    this.request?.unsubscribe();
    this.saving.set(true);
    this.error.set('');
    this.api.evaluate(parcel.id, this.draft).pipe(takeUntilDestroyed(this.destroy),
      finalize(() => this.saving.set(false))).subscribe({
      next: record => {
        this.records.update(records => [record, ...records].slice(0, 20));
        this.selected.set(record);
        this.loadHistory();
      },
      error: (error: HttpErrorResponse) => this.error.set(error.status === 422
        ? 'Vérifiez les mesures, les sources et la période du cycle.'
        : error.status === 409 ? 'La parcelle a changé. Rechargez-la avant de réessayer.'
        : 'La recommandation est indisponible. Réessayez dans quelques instants.'),
    });
  }

  private emptyDraft() {
    return {
      parcelleAuMaroc: false,
      climat: {temperature_moyenne_c: null as number | null, debut_saison: '', fin_saison: '', source: ''},
      sol: {ph: null as number | null, profondeur_exploitable_cm: null as number | null, drainage: '', source: ''},
      eau: {disponibilite_effective_mm: null as number | null, source: ''},
    };
  }
}
