import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule, NgForm } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Subscription, finalize, of, switchMap } from 'rxjs';
import { IconComponent } from '../icon.component';
import { LocalizePipe } from '../localize.pipe';
import { Parcel, ParcelAgronomyInput, ParcelApiService, ParcelInput } from '../parcel-api.service';

type ParcelForm = Omit<ParcelInput, 'superficieHectares'> & {
  superficieHectares: number | null;
  cropType: string;
  growthStage: string;
  soilType: string;
  fieldCapacityM3M3: number | null;
  permanentWiltingPointM3M3: number | null;
  rootDepthM: number | null;
  depletionFraction: number | null;
  cropCoefficient: number | null;
  irrigationMethod: string;
  irrigationEfficiency: number | null;
  flowRateM3H: number | null;
  irrigationConstraintsJson: string;
};

function emptyForm(): ParcelForm {
  return {
    nom:'', localisation:'', superficieHectares:null, latitude:null, longitude:null,
    cropType:'', growthStage:'', soilType:'', fieldCapacityM3M3:null,
    permanentWiltingPointM3M3:null, rootDepthM:null, depletionFraction:null,
    cropCoefficient:null, irrigationMethod:'', irrigationEfficiency:null,
    flowRateM3H:null, irrigationConstraintsJson:'',
  };
}

@Component({
  selector: 'app-parcel-directory',
  imports: [FormsModule, DatePipe, DecimalPipe, LocalizePipe, RouterLink, IconComponent],
  templateUrl: './parcel-directory.component.html',
  styleUrl: './parcel-directory.component.scss'
})
export class ParcelDirectoryComponent {
  private readonly api = inject(ParcelApiService);
  private readonly destroy = inject(DestroyRef);
  private readonly route = inject(ActivatedRoute);
  private detailRequest?: Subscription;
  readonly parcels = signal<Parcel[]>([]);
  readonly selected = signal<Parcel | null>(null);
  readonly query = signal('');
  readonly loading = signal(false);
  readonly loadingDetail = signal(false);
  readonly saving = signal(false);
  readonly mode = signal<'create' | 'edit' | null>(null);
  readonly listError = signal('');
  readonly detailError = signal('');
  readonly formError = signal('');
  readonly conflict = signal(false);
  readonly status = signal('');
  readonly filtered = computed(() => {
    const search = this.query().trim().toLocaleLowerCase('fr');
    return this.parcels().filter(parcel => [parcel.nom, parcel.localisation]
      .some(value => value.toLocaleLowerCase('fr').includes(search)));
  });
  draft: ParcelForm = emptyForm();
  private formParcel: Parcel | null = null;

  constructor() {
    this.reload();
    this.route.queryParamMap.pipe(takeUntilDestroyed()).subscribe(params => {
      const id = params.get('parcelId');
      if (id) this.open(id);
    });
  }

  reload(): void {
    if (this.loading()) return;
    this.loading.set(true);
    this.listError.set('');
    this.api.list().pipe(takeUntilDestroyed(this.destroy), finalize(() => this.loading.set(false))).subscribe({
      next: parcels => this.parcels.set(parcels),
      error: error => this.listError.set(this.message(error, 'Impossible de charger les parcelles.'))
    });
  }

  open(id: string): void {
    if (this.saving()) return;
    this.detailRequest?.unsubscribe();
    this.cancelEdit();
    this.selected.set(null);
    this.detailError.set('');
    this.loadingDetail.set(true);
    this.detailRequest = this.api.get(id)
      .pipe(takeUntilDestroyed(this.destroy), finalize(() => this.loadingDetail.set(false)))
      .subscribe({
        next: parcel => {
          this.selected.set(parcel);
          this.parcels.update(rows => rows.map(row => row.id === parcel.id ? parcel : row));
        },
        error: error => this.detailError.set(this.message(error, 'Impossible de consulter la parcelle.'))
      });
  }

  startCreate(): void {
    this.detailRequest?.unsubscribe();
    this.formParcel = null;
    this.draft = emptyForm();
    this.startForm('create');
  }

  startEdit(parcel: Parcel): void {
    this.formParcel = parcel;
    this.draft = {
      nom:parcel.nom, localisation:parcel.localisation, superficieHectares:parcel.superficieHectares,
      latitude:parcel.latitude, longitude:parcel.longitude, cropType:parcel.cropType ?? '',
      growthStage:parcel.growthStage ?? '', soilType:parcel.soilType ?? '',
      fieldCapacityM3M3:parcel.fieldCapacityM3M3, permanentWiltingPointM3M3:parcel.permanentWiltingPointM3M3,
      rootDepthM:parcel.rootDepthM, depletionFraction:parcel.depletionFraction,
      cropCoefficient:parcel.cropCoefficient, irrigationMethod:parcel.irrigationMethod ?? '',
      irrigationEfficiency:parcel.irrigationEfficiency, flowRateM3H:parcel.flowRateM3H,
      irrigationConstraintsJson:parcel.irrigationConstraintsJson ?? '',
    };
    this.startForm('edit');
  }

  private startForm(mode: 'create' | 'edit'): void {
    this.formError.set('');
    this.status.set('');
    this.conflict.set(false);
    this.mode.set(mode);
  }

  cancelEdit(): void {
    this.mode.set(null);
    this.formParcel = null;
    this.formError.set('');
    this.conflict.set(false);
  }

  reloadConflict(): void {
    if (this.formParcel) this.open(this.formParcel.id);
  }

  submit(form: NgForm): void {
    if (form.invalid) {
      this.formError.set('Vérifiez les champs indiqués : nom, localisation, superficie et valeurs numériques autorisées.');
      form.control.markAllAsTouched();
      return;
    }
    this.save();
  }

  save(): void {
    if (this.saving() || this.conflict()) return;
    const {nom, localisation, superficieHectares, latitude, longitude} = this.draft;
    if (!nom.trim() || !localisation.trim() || superficieHectares === null || superficieHectares <= 0) {
      this.formError.set('Renseignez un nom, une localisation et une superficie supérieure à zéro.');
      return;
    }
    if ((latitude === null) !== (longitude === null)) {
      this.formError.set('Saisissez les deux coordonnées, ou laissez les deux champs vides.');
      return;
    }
    if (latitude !== null && (!Number.isFinite(latitude) || latitude < -90 || latitude > 90)
        || longitude !== null && (!Number.isFinite(longitude) || longitude < -180 || longitude > 180)) {
      this.formError.set('La latitude doit être comprise entre -90 et 90 et la longitude entre -180 et 180.');
      return;
    }
    const agronomy = this.readAgronomy();
    if (agronomy === undefined) return;
    const value = {nom:nom.trim(), localisation:localisation.trim(), superficieHectares, latitude, longitude};
    const target = this.formParcel;
    this.saving.set(true);
    this.formError.set('');
    const request = target ? this.api.update(target.id, value, target.version) : this.api.create(value);
    let parcelSaved = false;
    request.pipe(
      switchMap(saved => {
        parcelSaved = true;
        return agronomy ? this.api.updateAgronomy(saved.id, agronomy) : of(saved);
      }),
      takeUntilDestroyed(this.destroy),
      finalize(() => this.saving.set(false))
    ).subscribe({
      next: saved => {
        this.parcels.update(rows => target ? rows.map(row => row.id === saved.id ? saved : row) : [saved, ...rows]);
        this.selected.set(saved);
        this.detailError.set('');
        this.cancelEdit();
        this.status.set(target ? 'Parcelle modifiée.' : 'Parcelle créée.');
      },
      error: (error: HttpErrorResponse) => {
        this.conflict.set(error.status === 409);
        this.formError.set(parcelSaved
          ? 'La parcelle est enregistrée, mais ses caractéristiques agronomiques n’ont pas été enregistrées. Rechargez-la et réessayez.'
          : this.message(error, 'Impossible d’enregistrer la parcelle.'));
        if (parcelSaved) this.reload();
      }
    });
  }

  missingAgronomy(parcel: Parcel): string[] {
    const required: [keyof Parcel, string][] = [
      ['cropType', 'Culture'], ['soilType', 'Type de sol'], ['fieldCapacityM3M3', 'Capacité au champ'],
      ['permanentWiltingPointM3M3', 'Point de flétrissement'], ['rootDepthM', 'Profondeur racinaire'],
      ['depletionFraction', 'Fraction de déplétion'], ['cropCoefficient', 'Coefficient cultural'],
      ['irrigationMethod', 'Méthode d’irrigation'], ['irrigationEfficiency', 'Efficience d’irrigation'],
    ];
    return required.filter(([field]) => parcel[field] === null || parcel[field] === '').map(([, label]) => label);
  }

  private readAgronomy(): ParcelAgronomyInput | null | undefined {
    const draft = this.draft;
    const supplied = [
      draft.cropType, draft.growthStage, draft.soilType, draft.irrigationMethod,
      draft.irrigationConstraintsJson,
    ].some(value => value.trim() !== '') || [
      draft.fieldCapacityM3M3, draft.permanentWiltingPointM3M3, draft.rootDepthM,
      draft.depletionFraction, draft.cropCoefficient, draft.irrigationEfficiency, draft.flowRateM3H,
    ].some(value => value !== null);
    if (!supplied) return null;

    if (draft.permanentWiltingPointM3M3 !== null && draft.fieldCapacityM3M3 !== null
        && draft.permanentWiltingPointM3M3 >= draft.fieldCapacityM3M3
        || draft.fieldCapacityM3M3 !== null && draft.fieldCapacityM3M3 > 1
        || draft.permanentWiltingPointM3M3 !== null && draft.permanentWiltingPointM3M3 < 0
        || draft.rootDepthM !== null && draft.rootDepthM <= 0
        || draft.depletionFraction !== null && (draft.depletionFraction < 0 || draft.depletionFraction > 1)
        || draft.cropCoefficient !== null && draft.cropCoefficient <= 0
        || draft.irrigationEfficiency !== null && (draft.irrigationEfficiency < 0 || draft.irrigationEfficiency > 1)
        || draft.flowRateM3H !== null && draft.flowRateM3H <= 0) {
      this.formError.set('Vérifiez les plages des caractéristiques et le rapport entre le point de flétrissement et la capacité au champ.');
      return undefined;
    }
    let constraints: string = '{}';
    if (draft.irrigationConstraintsJson.trim()) {
      try {
        const parsed: unknown = JSON.parse(draft.irrigationConstraintsJson);
        if (parsed === null || typeof parsed !== 'object' || Array.isArray(parsed)) throw new Error();
        constraints = JSON.stringify(parsed);
      } catch {
        this.formError.set('Les contraintes d’irrigation doivent être un objet JSON valide.');
        return undefined;
      }
    }
    return {
      cropType: draft.cropType.trim() || null, growthStage: draft.growthStage.trim() || null,
      soilType: draft.soilType.trim() || null, fieldCapacityM3M3: draft.fieldCapacityM3M3,
      permanentWiltingPointM3M3: draft.permanentWiltingPointM3M3, rootDepthM: draft.rootDepthM,
      depletionFraction: draft.depletionFraction, cropCoefficient: draft.cropCoefficient,
      irrigationMethod: draft.irrigationMethod.trim() || null, irrigationEfficiency: draft.irrigationEfficiency,
      flowRateM3H: draft.flowRateM3H, irrigationConstraintsJson: constraints,
    };
  }

  remove(parcel: Parcel, dialog: HTMLDialogElement): void {
    if (this.saving()) return;
    this.saving.set(true);
    this.detailError.set('');
    this.status.set('');
    this.api.remove(parcel.id)
      .pipe(takeUntilDestroyed(this.destroy), finalize(() => this.saving.set(false)))
      .subscribe({
        next: () => {
          this.selected.set(null);
          this.parcels.update(rows => rows.filter(row => row.id !== parcel.id));
          this.status.set('Parcelle supprimée.');
          dialog.close();
        },
        error: error => {
          this.detailError.set(this.message(error, 'Impossible de supprimer la parcelle.'));
          dialog.close();
        }
      });
  }

  private message(error: HttpErrorResponse, fallback: string): string {
    if (error.status === 400) return 'Vérifiez les champs du formulaire.';
    if (error.status === 401 || error.status === 403) return 'Votre compte ne peut pas effectuer cette action.';
    if (error.status === 404) return 'Cette parcelle est introuvable pour votre compte.';
    if (error.status === 409) return 'La parcelle a changé depuis son ouverture. Rechargez-la avant de modifier.';
    return fallback;
  }
}
