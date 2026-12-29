import { Component, DestroyRef, InjectionToken, Injector, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { OidcAuthService } from './oidc-auth.service';
import { NotificationItem, NotificationService } from './notification.service';
import { HistoryApiService, HistoryEvent } from './history-api.service';
import { ReportApiService, ReportMetadata } from './report-api.service';
import { AdditionalPage } from './additional-pages';
import { AdditionalLanguageService } from './additional-language.service';
import { matchesWorkspaceQuery } from './role-workspace-demo';
import { Account } from './account';
import { LayoutState } from './layout-state';
import { Language } from './dashboard-language';
import { StandardSelectDirective } from './standard-select.directive';
import { SessionContext } from './session-context';
import { roleText } from './role-workspace-language';
import { DashboardLanguage } from './dashboard-language';

export const ADDITIONAL_PAGE_PREVIEW = new InjectionToken<boolean>('AdditionalPagePreview');

@Component({selector:'app-additional-page',standalone:true,imports:[RouterLink,FormsModule,StandardSelectDirective],templateUrl:'./additional-page.component.html',styleUrls:['./additional-page.component.scss','./premium-public.scss','./public-service-pages.scss']})
export class AdditionalPageComponent {
  readonly page=inject(ActivatedRoute).snapshot.data['page'] as AdditionalPage;
  readonly auth=inject(OidcAuthService);
  readonly session=inject(SessionContext);
  private readonly locale=inject(DashboardLanguage);
  readonly notifications=inject(NotificationService);
  private readonly historyApi=inject(HistoryApiService);
  private readonly reportApi=inject(ReportApiService);
  readonly language=inject(AdditionalLanguageService);
  readonly account=inject(Account);
  private readonly injector=inject(Injector);
  private readonly destroyRef=inject(DestroyRef);
  readonly preview=inject(ADDITIONAL_PAGE_PREVIEW,{optional:true})===true;
  readonly status=signal('');
  readonly authError=signal('');
  readonly authStarting=signal(false);
  readonly loading=signal(false);
  readonly busy=signal(false);
  readonly error=signal('');
  readonly total=signal(0);
  readonly pageIndex=signal(0);
  readonly items=signal<NotificationItem[]>([]);
  readonly reports=signal<ReportMetadata[]>([]);
  readonly events=signal<HistoryEvent[]>([]);
  readonly unread=signal(false);
  readonly helpQuery=signal('');
  readonly faqQuery=signal('');
  readonly draft=signal<{subject:string; message:string}|null>(null);
  readonly notificationZone=signal(this.storedZone());
  readonly reportLinks = [
    {path:'rapports',label:'Rapports'},
    {path:'historique-activites',label:'Historique des activités'},
    {path:'tracabilite',label:'Traçabilité'}
  ];
  readonly faqEntries = [
    {question:'Comment accéder à mon espace ?',answer:'Choisissez Connexion dans le menu et identifiez-vous avec votre compte.'},
    {question:'Les résultats de diagnostic sont-ils définitifs ?',answer:'Non. Ils restent des hypothèses tant qu’ils ne sont pas confirmés par un conseiller.'},
    {question:'Pourquoi une liste peut-elle être vide ?',answer:'Les écrans indiquent explicitement l’absence de données lorsqu’aucune API ou mesure n’est disponible.'},
    {question:'Comment obtenir de l’aide ?',answer:'Consultez le Centre d’aide ou préparez une demande via Contact.', links:true}
  ];
  readonly helpEntries = [
    {id:'demarrage',label:'Bien démarrer',title:'Bien démarrer',text:'Commencez par consulter le tableau de bord, puis ouvrez Mes exploitations pour parcourir vos fermes et leurs parcelles.'},
    {id:'exploitations',label:'Exploitations',title:'Gérer une exploitation',text:'Utilisez les cartes d’exploitation pour ouvrir le détail d’une ferme et accéder à ses cultures.'},
    {id:'parcelles',label:'Parcelles',title:'Gérer les parcelles',text:'La cartographie virtuelle permet de sélectionner une parcelle et de consulter ses indicateurs disponibles.'},
    {id:'capteurs',label:'Capteurs',title:'Consulter les capteurs',text:'Les mesures affichées dépendent des données disponibles.'},
    {id:'irrigation',label:'Irrigation',title:'Préparer une irrigation',text:'Les recommandations restent indicatives jusqu’à validation et enregistrement par les fonctionnalités prévues.'},
    {id:'diagnostic',label:'Diagnostic',title:'Comprendre un diagnostic',text:'Une prédiction de maladie est une hypothèse et ne remplace pas une validation experte.'}
  ];
  get visibleHelp() {
    return this.helpEntries.filter(entry => matchesWorkspaceQuery(this.helpQuery(), [this.tr(entry.label),this.tr(entry.title),this.tr(entry.text)]));
  }
  get visibleFaq() {
    return this.faqEntries.filter(entry => matchesWorkspaceQuery(this.faqQuery(), [this.tr(entry.question),this.tr(entry.answer)]));
  }
  constructor() {
    if (this.page.kind === 'reports') { this.loadReports(); return; }
    if (this.page.kind === 'activity-history' || this.page.kind === 'traceability') { this.loadHistory(); return; }
    if (this.page.kind !== 'notifications') return;
    if (this.preview) {
      this.items.set([
        {id:'N-01',type:'DIAGNOSTIC',title:'Analyse à examiner',message:'Vérification proposée pour la parcelle de démonstration.',date:'2026-12-12T09:30:00Z',status:'NON_LUE',channel:'APPLICATION',reference:'AN-024'},
        {id:'N-02',type:'IRRIGATION',title:'Décision à examiner',message:'Une décision simulée est disponible.',date:'2026-12-12T08:45:00Z',status:'LUE',channel:'APPLICATION',reference:'IR-008'}
      ]);
    } else if (this.auth.authenticated) this.loadNotifications();
  }
  loadReports() {
    if (this.preview) return;
    this.loading.set(true);
    this.error.set('');
    this.reportApi.list().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: reports => { this.reports.set(reports); this.loading.set(false); },
      error: () => { this.error.set('Impossible de charger les rapports.'); this.loading.set(false); },
    });
  }
  downloadReport(report: ReportMetadata) {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.reportApi.download(report).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => { this.busy.set(false); this.status.set('Rapport PDF téléchargé.'); },
      error: () => { this.busy.set(false); this.error.set('Téléchargement du rapport impossible.'); },
    });
  }
  loadHistory() {
    if (this.preview) return;
    this.loading.set(true);
    this.error.set('');
    this.historyApi.list({size:50}).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: page => { this.events.set(page.content); this.loading.set(false); },
      error: () => { this.error.set('Impossible de charger l’historique.'); this.loading.set(false); },
    });
  }
  tr(value:string):string{return this.language.text(value);}
  roleLabel(): string {
    const role = this.session.activeRole();
    return role ? roleText(this.locale,role) : '';
  }
  get systemTitle() {
    switch (this.page.status) {
      case 401: return 'Session requise';
      case 403: return 'Accès refusé';
      case 404: return 'Page introuvable';
      case 503: return 'Service indisponible';
      default: return this.page.title;
    }
  }
  get systemDescription() {
    switch (this.page.status) {
      case 401: return 'Connectez-vous pour accéder à cette page.';
      case 403: return 'Votre compte ne permet pas d’accéder à cette page.';
      case 404: return 'La page demandée est introuvable.';
      case 503: return 'La vérification de la session est temporairement indisponible.';
      default: return 'La ressource demandée n’est pas disponible.';
    }
  }
  get isPublic(){return !!this.page.public;} get demo(){return !this.auth.authenticated || ['advisor','analyses','analysis-detail','irrigation-review','irrigation-detail','admin','accounts','account-detail','account-validations','roles','reports','activity-history','traceability'].includes(this.page.kind);}
  login(action?:string){if (!this.preview) void this.auth.login(action);}
  openAccountFlow() {
    if (this.preview || this.authStarting()) return;
    this.authError.set('');
    this.authStarting.set(true);
    void this.auth.login(undefined, undefined, 'forgot-credentials', this.language.selected())
      .catch(() => this.authError.set('Le service de compte est indisponible. Réessayez dans un instant.'))
      .finally(() => this.authStarting.set(false));
  }
  editProfile() { this.injector.get(LayoutState).openPanel('profile'); }
  focusSection(event: MouseEvent, id: string) {
    if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey) return;
    const section = document.getElementById(id);
    if (!section) return;
    event.preventDefault();
    section.focus({preventScroll:true});
    section.scrollIntoView({block:'start'});
  }

  private storedZone() {
    try { return localStorage.getItem('ard-al-khair.notification-zone') === 'UTC' ? 'UTC' : 'Africa/Casablanca'; }
    catch { return 'Africa/Casablanca'; }
  }
  savePreferences(event: Event, language: string, zone: string, enabled: boolean) {
    event.preventDefault();
    if (['fr','en','ar'].includes(language)) this.language.select(language as Language);
    this.account.setNotifications(enabled);
    this.notificationZone.set(zone === 'UTC' ? 'UTC' : 'Africa/Casablanca');
    try { if (!this.preview) localStorage.setItem('ard-al-khair.notification-zone', this.notificationZone()); }
    catch { /* The setting is still usable in the current view. */ }
    this.status.set('Préférences appliquées sur cet appareil.');
  }
  prepareContact(event: Event, subject: string, message: string) {
    event.preventDefault();
    this.status.set('');
    this.draft.set(null);
    if (!subject.trim() || !message.trim()) {
      this.status.set('Renseignez un sujet et un message.');
      return;
    }
    this.draft.set({subject:subject.trim(),message:message.trim()});
    this.status.set('Brouillon préparé. Aucun message envoyé.');
  }
  async copyContact(value: {subject:string;message:string}) {
    try {
      await navigator.clipboard.writeText(value.subject + '\n\n' + value.message);
      this.status.set('Brouillon copié.');
    } catch {
      this.status.set('Sélectionnez le texte du brouillon pour le copier.');
    }
  }
  get visibleNotifications() {
    return this.preview && this.unread() ? this.items().filter(row => row.status === 'NON_LUE') : this.items();
  }
  notificationText(value: string, fallback: string) {
    return this.tr(value?.trim() || fallback);
  }
  formatDate(value: string) {
    const date = new Date(value);
    return Number.isNaN(date.getTime()) ? '—' : new Intl.DateTimeFormat(this.language.selected(),
      {dateStyle:'medium',timeStyle:'short',timeZone:this.notificationZone()}).format(date);
  }
  filterNotifications(value: boolean) {
    this.unread.set(value);
    if (!this.preview) this.loadNotifications(0);
  }
  loadNotifications(page = this.pageIndex()) {
    if (!this.auth.authenticated || this.preview || this.loading()) return;
    this.loading.set(true);
    this.error.set('');
    this.notifications.list(page,this.unread()).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: result => { this.items.set(result.items); this.total.set(result.total); this.pageIndex.set(page); this.loading.set(false); },
      error: () => { this.items.set([]); this.total.set(0); this.loading.set(false); this.error.set('Impossible de charger les notifications.'); }
    });
  }
  markRead(item: NotificationItem) {
    if (item.status !== 'NON_LUE' || this.busy()) return;
    if (this.preview) { this.items.update(rows => rows.map(row => row.id === item.id ? {...row,status:'LUE'} : row)); return; }
    this.busy.set(true);
    this.error.set('');
    this.notifications.markRead(item.id).pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => { this.busy.set(false); this.loadNotifications(this.unread() ? 0 : this.pageIndex()); },
      error: () => { this.busy.set(false); this.error.set('La confirmation de lecture a échoué.'); }
    });
  }
  markAll() {
    if (this.busy()) return;
    if (this.preview) { this.items.update(rows => rows.map(row => row.status === 'NON_LUE' ? {...row,status:'LUE'} : row)); return; }
    this.busy.set(true);
    this.error.set('');
    this.notifications.markAllRead().pipe(takeUntilDestroyed(this.destroyRef)).subscribe({
      next: () => { this.busy.set(false); this.loadNotifications(0); },
      error: () => { this.busy.set(false); this.error.set('La confirmation de lecture a échoué.'); }
    });
  }
}
