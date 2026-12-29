import { ScreenDirectory } from './screen-directory';
import { FarmDirectory } from '../pages/exploitations/farm-data';
import { AtlasRecords } from '../pages/ferme/atlas-data';
import { StandardSelectDirective } from '../standard-select.directive';
import { LocalizePipe } from '../localize.pipe';
import { NgTemplateOutlet, DatePipe } from '@angular/common';
import { Component, DestroyRef, Input, TemplateRef, ViewChild, OnDestroy, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, finalize } from 'rxjs';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { IconComponent } from '../icon.component';
import { Page, sections } from '../pages';
import { SeriesChartComponent } from './series-chart.component';
import { Panel } from './model';
import { DemoState } from './demo-state';
import { DiseaseApiService, DiseasePrediction, DiseasePredictionItem, DiseaseResult } from '../disease-api.service';
import { ReportApiService } from '../report-api.service';
import { DiagnosticParcel } from '../disease-api.service';
import { DiseaseImageDirective } from '../disease-image.directive';
import { OidcAuthService } from '../oidc-auth.service';


const options: Record<string,string[]> = {
  Exploitation:['Ferme Al Atlas','Toutes','Exploitation Oued Zem','Domaine Al Ghazala','Ferme Al Amal','Domaine Tafilalet'],
  Parcelle:['P-02','Toutes','P-01','P-03','P-04','P-05'],
  Culture:['Toutes','Olivier','Tomate','Blé tendre','Vigne','Oranger','Maïs','Poivron','Pomme de terre'],
  Période:['7 derniers jours','01 oct. 2026 – 15 nov. 2026','Période personnalisée','Novembre 2026','Octobre 2026','Toutes'],
  État:['Tous','Saine','À surveiller','À risque'],
  Source:['Toutes','ERA5-Land','SMAP','Données simulées'],
  Variable:['Température','Humidité du sol','Précipitations','Humidité'],
  Région:['Toutes','Région Meknès','Région Khouribga','Région Berkane','Région Agadir','Région Fès'],
  'Trier par':['Plus récente','Nom','Superficie'],
  Méthode:['Toutes','Goutte-à-goutte','Localisée'],
  Résultat:['Tous','Saine','Mildiou de la tomate','Alternariose','Oïdium','Tache foliaire'],
  'Type d’alerte':['Tous','Forte pluie','Chaleur intense','Vent violent','Gel','Sécheresse']
};
const diseaseCultures = ['Apple','Blueberry','Cherry_(including_sour)','Corn_(maize)','Grape','Orange','Peach','Pepper,_bell','Potato','Raspberry','Soybean','Squash','Strawberry','Tomato'];
const cultureLabels: Record<string, string> = {
  Apple: 'Pomme',
  Blueberry: 'Myrtille',
  'Cherry_(including_sour)': 'Cerisier',
  'Corn_(maize)': 'Maïs',
  Grape: 'Raisin / Vigne',
  Orange: 'Oranger',
  Peach: 'Pêcher',
  'Pepper,_bell': 'Poivron',
  Potato: 'Pomme de terre',
  Raspberry: 'Framboisier',
  Soybean: 'Soja',
  Squash: 'Courge',
  Strawberry: 'Fraisier',
  Tomato: 'Tomate'
};
const tabLinks: Record<string,string> = {'Données & Capteurs':'capteurs','Diagnostic maladies':'diagnostic','Irrigation':'irrigation','Historique des interventions':'interventions'};
const historyPages = new Set(['mesures','historique-meteo','diagnostics','irrigations']);

@Component({
  selector: 'app-screen',
  standalone: true,
  imports:[StandardSelectDirective,LocalizePipe,NgTemplateOutlet,FormsModule,RouterLink,IconComponent,SeriesChartComponent,DiseaseImageDirective,DatePipe],
  templateUrl: './screen.component.html',
  styleUrl: './screen.component.scss'
})
export class ScreenComponent implements OnDestroy {
  @Input() columnsLayout = '1fr';
  @Input() areasLayout = 'none';
  @ViewChild('card', {static:true}) card!: TemplateRef<{$implicit:Panel; area:string}>;
  readonly page = inject(ActivatedRoute).snapshot.data['page'] as Page;
  readonly screen = inject(ScreenDirectory).get(this.page.slug);
  readonly group = sections.find(section => section.id === this.page.group);
  readonly filters: Record<string,string> = {};
  readonly farmDirectory=inject(FarmDirectory);
  readonly plotDirectory=inject(AtlasRecords);
  readonly diagnosticPage = ['diagnostic', 'diagnostics'].includes(this.page.slug);
  cultureLabel(option: string): string {
    return option === 'Toutes' ? 'Détection automatique' : (cultureLabels[option] ?? option);
  }
  get options():Record<string,string[]>{
    const available=this.plotDirectory.plots().map(p=>p.code);
    const headers=this.screen.panels.find(p=>p.kind==='table');
    const cultureIndex=headers?.headers?.indexOf('Culture')??-1;
    const crops=new Set(this.plotDirectory.plots().map(p=>p.crop));
    if(cultureIndex>=0)for(const row of headers?.rows??[])if(row[cultureIndex])crops.add(row[cultureIndex]);
    const cultureOptions = ['diagnostic','diagnostics'].includes(this.page.slug) ? diseaseCultures : ['Toutes',...crops];
    return {...options,Exploitation:[...this.farmDirectory.farms().map(f=>f.name),'Toutes'],
      Parcelle:[...available.filter(c=>c==='P-02'),'Toutes',...available.filter(c=>c!=='P-02')],Culture:cultureOptions};
  }
  ngOnInit(){
    const query=this.routeParams;
    const code=query.get('parcelle');
    const farmId=query.get('exploitation')||'atlas';
    if(this.plotDirectory.plots().some(p=>p.code===code&&(p.farmId??'atlas')===farmId)){
      this.filters['Parcelle']=code!;
      this.form.plot=code!;
      this.filters['Exploitation']=this.farmDirectory.farms().find(f=>f.id===farmId)?.name??'';
      if(this.page.slug==='interventions' && query.get('action')==='ajouter')this.action('Nouvelle intervention');
    }
    if (this.diagnosticPage && this.auth.authenticated) {
      this.loadParcels();
      this.refreshDiseaseHistory();
      this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroy)).subscribe(params => {
        const id = params.get('diagnostic');
        if (id) this.openDiagnosis(id);
      });
    }
  }
  private readonly route = inject(ActivatedRoute);
  private readonly routeParams = this.route.snapshot.queryParamMap;
  readonly tab = signal(this.screen.tabs?.[0] ?? '');
  readonly activeRow = signal<string[] | null>(null);
  readonly status = signal('');
  readonly modal = signal('');
  readonly demo = inject(DemoState);
  private readonly diseaseApi = inject(DiseaseApiService);
  private readonly reportApi = inject(ReportApiService);
  private readonly destroy = inject(DestroyRef);
  readonly auth = inject(OidcAuthService);
  readonly parcels = signal<DiagnosticParcel[]>([]);
  readonly parcelId = signal('');
  readonly parcelsLoading = signal(false);
  readonly parcelsError = signal('');
  readonly parcelFormOpen = signal(false);
  parcelName = '';
  parcelLocation = '';
  parcelArea: number | null = null;
  parcelSaving = false;
  readonly assigned = signal(false);
  readonly reviewSaving = signal(false);
  readonly reportSaving = signal(false);
  readonly historyLoading = signal(false);
  readonly historyError = signal('');
  reviewEmail = '';
  reviewNote = '';
  selectedClass = '';
  private historyRequest?: Subscription;
  private detailRequest?: Subscription;
  readonly imageUrl = signal('');
  readonly fileName = signal('');
  readonly automatic = signal(true);
  readonly frequency = signal('Toutes les 24 heures');
  confidence(): number {
    return parseFloat((this.activeRow()?.[4] ?? '96,7').replace(',','.'));
  }
  readonly analyzed = signal(false);
  readonly analyzing = signal(false);
  readonly prediction = signal<DiseaseResult | null>(null);
  readonly predictionRecord = signal<DiseasePrediction | null>(null);
  readonly diseaseHistory = signal<DiseasePrediction[]>([]);
  readonly predictionError = signal('');
  private selectedImage?: File;
  readonly selectedDay = signal(18);
  readonly monthOffset = signal(0);
  readonly zoom = signal(1);
  readonly refresh = signal(0);
  readonly plot = signal('P-02');
  readonly toggleSeries = signal(0);
  readonly showsExport = historyPages.has(this.page.slug);
  get monthDays(): number[] {
    const month = new Date(2026, 10 + this.monthOffset(), 1);
    const dayCount = new Date(month.getFullYear(), month.getMonth() + 1, 0).getDate();
    const padding = this.tab() === 'Semaine' ? 0 : (month.getDay() + 6) % 7;
    const days = Array.from({length:dayCount},(_,index)=>index+1);
    return this.tab() === 'Semaine' ? days.slice(14,21) : [...Array<number>(padding).fill(0), ...days];
  }

  setCalendarDay(day: number): void {
    this.selectedDay.set(day);
    const date = new Date(2026, 10 + this.monthOffset(), day);
    this.form.date = [date.getFullYear(),date.getMonth()+1,date.getDate()].map(value=>String(value).padStart(2,'0')).join('-');
  }

  get title(): string {
    return this.demo.modifiedNames()[this.page.slug] ?? this.page.title;
  }

  farmRows(panel: Panel): string[][] {
    const rows = [...(panel.rows ?? []), ...(this.demo.additions()[this.page.slug] ?? [])];
    const result = rows.filter(row =>
      (!this.filters['Exploitation'] || this.filters['Exploitation'] === 'Toutes' || row[0] === this.filters['Exploitation']) &&
      (!this.filters['Région'] || this.filters['Région'] === 'Toutes' || row[1] === this.filters['Région']));
    if (this.filters['Trier par'] === 'Nom') return result.sort((a,b)=>a[0].localeCompare(b[0],'fr'));
    if (this.filters['Trier par'] === 'Superficie') return result.sort((a,b)=>parseFloat(b[2])-parseFloat(a[2]));
    return result;
  }
  readonly week = ['Lun','Mar','Mer','Jeu','Ven','Sam','Dim'];
  readonly forecasts = [['Dim. 15','24° / 12°','0 mm'],['Lun. 16','26° / 13°','0 mm'],['Mar. 17','24° / 12°','0 mm'],['Mer. 18','23° / 13°','2 mm'],['Jeu. 19','25° / 14°','0 mm'],['Ven. 20','24° / 13°','0 mm'],['Sam. 21','25° / 13°','0 mm']];
  readonly form = {date:'2026-11-20',label:'',plot:'P-02',amount:28,method:'Goutte-à-goutte'};

  adjustZoom(step: number): void {
    this.zoom.update(value => Math.min(2, Math.max(1, value + step)));
  }

  changeMonth(step: number): void {
    this.monthOffset.update(value => value + step);
  }

  get monthLabel(): string {
    return new Intl.DateTimeFormat('fr',{month:'long',year:'numeric'}).format(new Date(2026,10+this.monthOffset(),1));
  }

  get columns(): string {
    if (['tableau-de-bord','meteo','alertes'].includes(this.page.slug)) return 'three';
    if (['parcelles','diagnostics','irrigations','mesures','interventions','supervision','simulation','capteurs','historique-meteo'].includes(this.page.slug)) return 'left-wide';
    return '';
  }

  get panels(): Panel[] {
    const tab = this.tab();
    const panels = this.screen.panels;
    if (this.page.slug === 'parcelles') return tab === 'Carte' ? panels.slice(0,2) : [{...panels[2],wide:true}];
    if (tab === 'Culture & Productions') return panels.filter(panel=>panel.title === 'Culture actuelle');
    if (tab === 'Sol & Caractéristiques') return panels.filter(panel=>panel.title === tab);
    if (tab === 'Parcelles (5)') return panels.filter(panel=>panel.kind === 'table');
    if (tab === 'Informations générales') return panels.filter(panel=>panel.title === tab);
    if (this.page.slug === 'planification' && tab === 'Liste') return panels.filter(panel=>panel.kind !== 'calendar');
    return panels;
  }

  get inlineChartTabs():boolean { return ['recalcul','irrigation','previsions-irrigation'].includes(this.page.slug); }
  readonly dashboardModels = [
    {title:'Diagnostic des maladies',detail:'Maladie détectée : Tache foliaire',annotation:'Confiance : 93 %',route:'diagnostic',icon:'Leaf'},
    {title:'Irrigation intelligente',detail:'Besoin estimé : 18 mm',annotation:'Recommandation : Irriguer dans 2 jours',route:'irrigation',icon:'Droplet'},
    {title:'Prévisions et risques',detail:'Risque de chaleur : Modéré',annotation:'Confiance : 87 %',route:'alertes',icon:'CloudSun'}
  ];
  readonly dashboardEvents = [
    {title:'Diagnostic de maladie effectué',detail:'Parcelle P-03 – Tache foliaire (93 %)',state:'Réalisée',time:'Aujourd’hui à 10:24',icon:'Check'},
    {title:'Recommandation d’irrigation générée',detail:'Parcelle P-01 – Irriguer dans 2 jours',state:'Planifiée',time:'Aujourd’hui à 08:17',icon:'Clock'},
    {title:'Données de capteurs mises à jour',detail:'Parcelle P-02 – Humidité du sol : 22 %',state:'En attente',time:'Hier à 18:40',icon:'Radio'}
  ];
  readonly filterActions = ['mesures','diagnostics','irrigations','historique-meteo','irrigation','recalcul','previsions-irrigation','meteo','evolution-meteo','alertes'];
  readonly rangeStart = signal('');
  readonly rangeEnd = signal('');
  get isCustomPeriod(): boolean { return this.filters['Période'] === 'Période personnalisée'; }

  private inDateRange(header: string[] | undefined, row: string[]): boolean {
    if (!header || !this.filters['Période']) return true;
    const column = header.findIndex(text => text.startsWith('Date'));
    if (column < 0) return true;
    const match = row[column].match(/^(\d{1,2}) (oct|nov)\.? (\d{4})/);
    if (!match) return true;
    const iso = match[3]+'-'+(match[2]==='oct'?'10':'11')+'-'+match[1].padStart(2,'0');
    const periods:Record<string,string[]>={'7 derniers jours':['2026-11-09','2026-11-15'],'Octobre 2026':['2026-10-01','2026-10-31'],'Novembre 2026':['2026-11-01','2026-11-30'],'01 oct. 2026 – 15 nov. 2026':['2026-10-01','2026-11-15'],'Période personnalisée':[this.rangeStart(),this.rangeEnd()]};
    const [start,end]=periods[this.filters['Période']]??['',''];
    return (!start||iso>=start)&&(!end||iso<=end);
  }

  setDate(value: string, start: boolean): void {
    (start ? this.rangeStart : this.rangeEnd).set(value);
    this.pageNumber.set(1);
  }

  value(label: string): string {
    const histories = ['diagnostics','irrigations','historique-meteo','mesures'];
    if (this.filters[label] !== undefined) return this.filters[label];
    if(label==='Exploitation')return this.farmDirectory.farms().find(f=>f.id==='atlas')?.name??'Toutes';
    if (label === 'Période' && histories.includes(this.page.slug)) return '01 oct. 2026 – 15 nov. 2026';
    if (label === 'Parcelle' && ['diagnostics','irrigations','cultures','interventions'].includes(this.page.slug)) return 'Toutes';
    if (label === 'Culture' && ['diagnostic','diagnostics'].includes(this.page.slug)) return 'Tomato';
    if (label === 'Culture' && ['irrigation','recalcul','previsions-irrigation','meteo','planification','evolution-meteo'].includes(this.page.slug)) return this.plotDirectory.plots().find(p=>p.code==='P-02')?.crop??'Toutes';
    if (label === 'Culture' && ['mesures','capteurs','supervision','simulation'].includes(this.page.slug)) return 'Olivier';
    return this.options[label]?.[0] ?? '';
  }

  changeFilter(label: string, value: string): void {
    this.pageNumber.set(1);
    this.filters[label] = value;
    this.activeRow.set(null);
    if (this.page.slug === 'parcelles' && label === 'Parcelle') this.plot.set(value);
    if (this.page.slug === 'diagnostics' && label === 'Parcelle') this.refreshDiseaseHistory();
  }

  tabRoute(tab: string): string | null {
    return ['parcelle','parcelle-saine'].includes(this.page.slug) ? tabLinks[tab] ?? null : null;
  }

  readonly pageNumber = signal(1);
  readonly pageSize = signal(10);
  paginated(): boolean { return ['diagnostics','irrigations','historique-meteo'].includes(this.page.slug); }
  visibleRows(panel: Panel): string[][] {
    const rows = this.rowsFor(panel);
    if (!this.paginated()) return rows;
    const start = (this.pageNumber()-1)*this.pageSize();
    return rows.slice(start,start+this.pageSize());
  }
  setPageSize(value: number): void {
    this.pageSize.set(value);
    this.pageNumber.set(1);
  }

  showColumn(panel:Panel,index:number){
    if (panel.title === 'Historique des diagnostics' && index >= (panel.headers?.length ?? 0)) return false;
    const variable=this.filters['Variable'];
    if(!variable || !panel.headers || index===0 || !['mesures','historique-meteo'].includes(this.page.slug))return true;
    const header=panel.headers[index]??'';
    const prefixes:Record<string,string[]>={'Température':['Temp'],'Humidité':['Humidité'],'Humidité du sol':['Humidité du sol'],'Précipitations':['Précip']};
    return (prefixes[variable]??[variable]).some(prefix=>header.startsWith(prefix));
  }
  supportsSelection(panel:Panel):boolean {
    const atlas=this.farmDirectory.farms().find(f=>f.id==='atlas');
    if(this.filters['Exploitation'] && !['Toutes',atlas?.name].includes(this.filters['Exploitation']))return false;
    const plot=this.filters['Parcelle'], crop=this.filters['Culture'];
    const source=this.filters['Source'];
    if(source && source!=='Toutes' && source!=='Données simulées' && !panel.headers?.includes('Source')){
      const provided=JSON.stringify(this.screen.panels).includes(source);
      if(!provided)return false;
    }
    // The diagnostic result belongs to the uploaded image, not to the
    // static crop assigned to the demo parcel P-02. Keep it visible when a
    // user tests any of the 14 model cultures.
    if(this.page.slug === 'diagnostic' && panel.kind !== 'table') return true;
    if(panel.kind==='table')return !this.filters['Variable'] || (panel.headers??[]).some((_,i)=>i>0 && this.showColumn(panel,i));
    if(['upload','forms','calendar'].includes(panel.kind))return true;
    if(plot && !['Toutes','P-02'].includes(plot))return false;
    if(crop && !['Toutes',this.plotDirectory.plots().find(p=>p.code==='P-02')?.crop].includes(crop))return false;
    const period=this.filters['Période'];
    return !period || ['Toutes','7 derniers jours','Novembre 2026','01 oct. 2026 – 15 nov. 2026'].includes(period);
  }
  rowsFor(panel: Panel): string[][] {
    if (panel.title === 'Historique des diagnostics') return this.diseaseHistoryRows();
    const rows = panel === this.screen.panels.find(item=>item.kind === 'table')
      ? [...(this.demo.additions()[this.page.slug] ?? []),...(panel.rows ?? [])] : (panel.rows ?? []);
    return rows.filter(row => {
      if (!this.supportsSelection(panel) || !this.inDateRange(panel.headers,row)) return false;
      if (this.page.slug === 'interventions' && this.tab() !== 'Toutes' && panel.title === 'Liste des interventions' && row[1] !== this.tab()) return false;
      return Object.entries(this.filters).every(([label,value]) => {
        const index = panel.headers?.findIndex(header=>header === label || (label === 'Type d’alerte' && header === 'Type')) ?? -1;
        if(['Tous','Toutes'].includes(value))return true;
          if(index>=0)return row[index]===value;
          if(label==='Parcelle')return value==='P-02';
          if(label==='Culture')return value===this.plotDirectory.plots().find(p=>p.code==='P-02')?.crop;
          return true;
      });
    });
  }

  factsFor(panel: Panel): string[][] {
    const row = this.activeRow();
    const source = this.screen.panels.find(item=>item.kind === 'table');
    if (row && source?.headers && /^(Détail|Comparaison)/.test(panel.title)) {
      return source.headers.map((header,index)=>[header,row[index]]);
    }
    if (panel.title === 'Parcelle sélectionnée' && this.plot() !== 'P-02') {
      const plots = this.screen.panels[2].rows ?? [];
      const plot = plots.find(item => item[0] === this.plot());
      if (plot) return [['Parcelle',plot[0]],['État',plot[3]],['Superficie',plot[1]],['Culture',plot[2]],['Exploitation','Ferme Al Atlas']];
    }
    return panel.rows ?? [];
  }

  selectRow(panel: Panel, row: string[]): void {
    if (panel.title === 'Historique des diagnostics') {
      this.openDiagnosis(row[5]);
      return;
    }
    this.activeRow.set(row);
    if (panel.title === 'Liste des parcelles') {
      this.plot.set(row[0]);
      this.tab.set('Carte');
    }
  }

  get plotLinks(): boolean {
    return this.plot() === 'P-02';
  }

  action(label: string): void {
    if (label === 'Appliquer') {
      this.status.set('Filtres appliqués.');
      return;
    }
    if (/^(Ajouter|Nouvelle|Planifier|Modifier|Archiver|Supprimer)/.test(label)) {
      this.modal.set(label);
      return;
    }
    this.refresh.update(value=>value+1);
    this.status.set(label.startsWith('Synchroniser') ? 'Synchronisation de démonstration terminée.' : 'Les données simulées ont été actualisées.');
  }

  save(): void {
    const action = this.modal() || 'Planifier une irrigation';
    if (action === 'Planifier une irrigation') {
      this.demo.add(this.page.slug,[this.form.date,this.form.plot,'Tomate',this.form.amount+' mm',this.form.method,'Planifiée']);
    } else if (action === 'Nouvelle intervention') {
      this.demo.add(this.page.slug,[this.form.date,'Irrigation',this.form.plot,'Olivier',this.form.label,'Planifiée']);
    } else if (action === 'Ajouter une culture') {
      this.demo.add(this.page.slug,[this.form.label,'Ferme Al Atlas',this.form.plot,'—',this.form.date,'Planifiée','Saine']);
    } else if (action === 'Ajouter une source') {
      this.demo.add(this.page.slug,[this.form.label,'Simulée','Variable','Minute','2026','Démonstration','Disponible']);
    } else if (action === 'Ajouter une exploitation') {
      this.demo.add(this.page.slug,[this.form.label,'Région Meknès','0 ha','0','0','']);
    } else if (action === 'Modifier') {
      this.demo.rename(this.page.slug,this.form.label);
    } else {
      this.demo.archive(this.page.slug);
      this.status.set('Action de démonstration enregistrée pour cette session.');
      this.modal.set('');
      return;
    }
    this.status.set('Enregistrement ajouté aux données de démonstration.');
    this.modal.set('');
    this.form.label = '';
  }

  setImage(file?: File): void {
    if (!file || this.analyzing()) return;
    if (!['image/png', 'image/jpeg', 'image/webp'].includes(file.type) || file.size > 10 * 1024 * 1024) {
      this.status.set('Choisissez un fichier PNG, JPEG ou WEBP de 10 Mo maximum.');
      return;
    }
    if (this.imageUrl()) URL.revokeObjectURL(this.imageUrl());
    this.selectedImage = file;
    this.imageUrl.set(URL.createObjectURL(file));
    this.fileName.set(file.name);
    this.analyzed.set(false);
    this.prediction.set(null);
    this.predictionRecord.set(null);
    this.predictionError.set('');
  }

  loadParcels(): void {
    this.parcelsLoading.set(true);
    this.parcelsError.set('');
    this.diseaseApi.parcels().pipe(takeUntilDestroyed(this.destroy), finalize(() => this.parcelsLoading.set(false))).subscribe({
      next: parcels => this.parcels.set(parcels),
      error: error => this.parcelsError.set(this.diagnosticError(error, 'Impossible de charger vos parcelles.'))
    });
  }

  createDiagnosticParcel(): void {
    if (this.parcelSaving || !this.parcelArea || this.parcelArea <= 0 || !this.parcelName.trim() || !this.parcelLocation.trim()) return;
    this.parcelSaving = true;
    this.diseaseApi.createParcel(this.parcelName.trim(), this.parcelLocation.trim(), this.parcelArea)
      .pipe(takeUntilDestroyed(this.destroy), finalize(() => this.parcelSaving = false))
      .subscribe({
        next: parcel => {
          this.parcels.update(rows => [parcel, ...rows]);
          this.parcelId.set(parcel.id);
          this.parcelFormOpen.set(false);
        },
        error: error => this.parcelsError.set(this.diagnosticError(error, 'Impossible d’enregistrer la parcelle.'))
      });
  }

  analyze(): void {
    if (this.analyzing()) return;
    if (!this.selectedImage || !this.parcelId()) {
      this.status.set('Sélectionnez une parcelle et une image.');
      return;
    }
    this.analyzing.set(true);
    this.predictionError.set('');
    this.detailRequest?.unsubscribe();
    const culture = this.value('Culture');
    this.diseaseApi.predict(this.selectedImage, this.parcelId(), culture === 'Toutes' ? undefined : culture)
      .pipe(takeUntilDestroyed(this.destroy), finalize(() => this.analyzing.set(false))).subscribe({
        next: record => {
          this.showDiagnosis(record);
          this.analyzed.set(true);
          this.status.set('Diagnostic V7.6-E3 enregistré.');
          this.diseaseHistory.update(rows => [record, ...rows.filter(row => row.id !== record.id)]);
          this.refreshDiseaseHistory();
        },
        error: error => {
          this.prediction.set(null);
          this.predictionRecord.set(null);
          this.analyzed.set(false);
          this.predictionError.set(this.diagnosticError(error, 'Le diagnostic n’a pas pu être exécuté.'));
        }
      });
  }

  openDiagnosis(id: string): void {
    if (!id || this.analyzing() || this.reviewSaving()) return;
    this.detailRequest?.unsubscribe();
    this.predictionError.set('');
    this.predictionRecord.set(null);
    this.prediction.set(null);
    this.detailRequest = this.diseaseApi.diagnostic(id).pipe(takeUntilDestroyed(this.destroy)).subscribe({
      next: record => this.showDiagnosis(record),
      error: error => this.predictionError.set(this.diagnosticError(error, 'Ce diagnostic est indisponible pour votre compte.'))
    });
  }

  private showDiagnosis(record: DiseasePrediction): void {
    const result = this.parseDiseaseResult(record);
    if (!result) {
      this.predictionError.set('Le résultat enregistré est illisible.');
      return;
    }
    this.predictionRecord.set(record);
    this.prediction.set(result);
    this.reviewEmail = record.reviewEmail ?? '';
    this.reviewNote = '';
    this.selectedClass = '';
  }

  assignAdvisor(): void {
    const record = this.predictionRecord();
    if (!record?.owner || record.humanDecision || record.reviewEmail || this.reviewSaving()) return;
    this.reviewSaving.set(true);
    this.diseaseApi.assign(record.id, 'conseiller.demo@ardalkhair.local')
      .pipe(takeUntilDestroyed(this.destroy), finalize(() => this.reviewSaving.set(false))).subscribe({
        next: updated => {
          this.showDiagnosis(updated);
          this.status.set('Diagnostic mis à disposition du conseiller.');
        },
        error: error => this.status.set(this.diagnosticError(error, 'Impossible d’adresser le diagnostic.'))
      });
  }

  confirmHuman(confirmed: boolean): void {
    const record = this.predictionRecord();
    if (!record?.canReview || this.reviewSaving() || (confirmed && !this.selectedClass)) return;
    this.reviewSaving.set(true);
    this.diseaseApi.confirm(record.id, confirmed, this.selectedClass, this.reviewNote)
      .pipe(takeUntilDestroyed(this.destroy), finalize(() => this.reviewSaving.set(false))).subscribe({
        next: updated => {
          this.showDiagnosis(updated);
          this.diseaseHistory.update(rows => rows.map(row => row.id === updated.id ? updated : row));
          this.status.set(confirmed ? 'Diagnostic confirmé par le conseiller.' : 'Diagnostic rejeté par le conseiller.');
        },
        error: error => this.status.set(this.diagnosticError(error, 'La décision humaine n’a pas pu être enregistrée.'))
      });
  }

  predictedDisease(result = this.prediction()): string {
    if (!result) return 'Résultat indisponible';
    return result.resultat_principal?.maladie ?? this.topHypotheses(result)[0]?.maladie ?? 'Résultat indisponible';
  }

  predictedCulture(): string {
    return this.prediction()?.culture ?? this.predictionRecord()?.culture ?? 'Culture indéterminée';
  }

  predictedScore(result = this.prediction()): string {
    return this.formatScore(result?.resultat_principal?.score ?? this.topHypotheses(result)[0]?.score ?? result?.score);
  }

  predictedMeterValue(): number {
    const result = this.prediction();
    const score = result?.resultat_principal?.score ?? this.topHypotheses(result)[0]?.score ?? result?.score;
    return Number.isFinite(score) ? Number(score) * 100 : 0;
  }

  topHypotheses(result: DiseaseResult | null = this.prediction()): DiseasePredictionItem[] {
    const items = [result?.resultat_principal, ...(result?.resultats_secondaires ?? [])]
      .filter((item): item is DiseasePredictionItem => !!item?.classe && Number.isFinite(item.score));
    return [...new Map(items.map(item => [item.classe, item])).values()].sort((a, b) => b.score - a.score).slice(0, 3);
  }

  formatScore(score: number | undefined): string {
    return score == null || !Number.isFinite(score) ? '—' : `${(score * 100).toFixed(1)} %`;
  }

  humanDecisionLabel(): string {
    const entry = this.predictionRecord();
    if (entry?.humanDecision === 'REJECTED') return 'Rejeté par le conseiller';
    if (entry?.humanDecision === 'CONFIRMED') {
      const name = this.topHypotheses().find(item => item.classe === entry.humanClass)?.maladie;
      return name ? `Confirmé par le conseiller · ${name}` : 'Confirmé par le conseiller';
    }
    return entry?.reviewEmail ? 'En attente du conseiller' : 'Décision humaine en attente';
  }

  changeDiagnosticScope(assigned: boolean): void {
    this.assigned.set(assigned);
    this.prediction.set(null);
    this.predictionRecord.set(null);
    this.predictionError.set('');
    this.detailRequest?.unsubscribe();
    this.pageNumber.set(1);
    this.refreshDiseaseHistory();
  }

  private refreshDiseaseHistory(): void {
    this.historyRequest?.unsubscribe();
    this.historyLoading.set(true);
    this.historyError.set('');
    this.historyRequest = this.diseaseApi.history(this.assigned())
      .pipe(takeUntilDestroyed(this.destroy), finalize(() => this.historyLoading.set(false))).subscribe({
        next: records => this.diseaseHistory.set(records),
        error: error => this.historyError.set(this.diagnosticError(error, 'Impossible de charger les diagnostics.'))
      });
  }

  private diseaseHistoryRows(): string[][] {
    return this.diseaseHistory().map(record => {
      const result = this.parseDiseaseResult(record);
      return [new Date(record.createdAt).toLocaleString('fr-FR'), record.parcelName ?? 'Parcelle non renseignée',
        record.culture ?? result?.culture ?? '—', this.predictedDisease(result), this.predictedScore(result), record.id];
    });
  }

  private parseDiseaseResult(record: DiseasePrediction): DiseaseResult | null {
    try {
      const result = typeof record.result === 'string' ? JSON.parse(record.result) as DiseaseResult : record.result;
      return result && Array.isArray(result.resultats_secondaires) ? result : null;
    } catch { return null; }
  }

  generateReport(): void {
    if (this.reportSaving()) return;
    const record = this.predictionRecord();
    if (!record?.owner) return;
    this.reportSaving.set(true);
    this.reportApi.createAndDownload('disease', {diagnosticId: record.id})
      .pipe(takeUntilDestroyed(this.destroy), finalize(() => this.reportSaving.set(false))).subscribe({
        next: () => this.status.set('Rapport PDF généré et ajouté à l’historique.'),
        error: error => this.status.set(this.diagnosticError(error, 'Impossible de générer le rapport PDF.'))
      });
  }

  private diagnosticError(error: {status?: number; error?: {message?: string; detail?: string}}, fallback: string): string {
    if (error.status === 401) return 'Connectez-vous pour accéder à votre espace de diagnostic.';
    return error.error?.detail?.trim() || error.error?.message?.trim() || fallback;
  }

  ngOnDestroy(): void {
    if (this.imageUrl()) URL.revokeObjectURL(this.imageUrl());
    this.selectedImage = undefined;
  }

  download(kind: 'csv' | 'xls'): void {
    const panel = this.screen.panels.find(item=>item.kind === 'table');
    if (!panel?.headers) return;
    const rows = [panel.headers,...this.rowsFor(panel)].map(row=>row.filter((_,i)=>this.showColumn(panel,i)));
    const formatted = kind === 'csv'
      ? rows.map(row=>row.map(cell=>'"'+cell.replaceAll('"','""')+'"').join(';')).join('\r\n')
      : '<html><meta charset="utf-8"><table>'+rows.map(row=>'<tr>'+row.map(cell=>'<td>'+cell.replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;')+'</td>').join('')+'</tr>').join('')+'</table></html>';
    const url = URL.createObjectURL(new Blob(['\uFEFF',formatted],{type:kind === 'csv' ? 'text/csv;charset=utf-8' : 'application/vnd.ms-excel'}));
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = this.page.slug+'.'+kind;
    anchor.click();
    setTimeout(()=>URL.revokeObjectURL(url),1000);
  }

  chartDates(panel: Panel): string[] {
    if (this.page.slug === 'historique-meteo' || this.page.slug === 'mesures') return ['01 oct.','08 oct.','15 oct.','22 oct.','04 nov.','15 nov.'];
    if (panel.variant === 'meteo' || panel.variant === 'irrigation') return ['15 nov.','16 nov.','17 nov.','18 nov.','20 nov.','21 nov.'];
    return ['10 nov.','11 nov.','12 nov.','13 nov.','14 nov.','15 nov.'];
  }

  points(panel: Panel, secondary = false): string {
    const values = panel.values ?? [];
    return values.map((value,index)=>{
      const delta = this.refresh() % 3 + (this.screen.tabs?.indexOf(this.tab()) ?? 0);
      const adjusted = secondary ? value * .52 + 2 : value + delta * Math.cos(index);
      return (48 + index * 523 / Math.max(1,values.length-1))+','+(161-adjusted*3.6);
    }).join(' ');
  }

  isBadge(value: string): boolean {
    return /^(Saine|Active|Disponible|Réalisée|Validée|Planifiée|En cours|À surveiller|À risque|Modérée|Faible|Élevée)$/.test(value);
  }
}


