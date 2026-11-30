import { Component, computed, inject, signal } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { findPage, pages, sections } from './pages';
import { CropRegister } from './pages/cultures/crop-register';
import { IconComponent } from './icon.component';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, IconComponent],
  templateUrl: './app.component.html',
  styleUrl: './app.component.scss'
})
export class AppComponent {
  readonly crops=inject(CropRegister);
  readonly cropPage=computed(()=>this.current()?.slug==='cultures');
  readonly subtitles: Record<string,string> = {
    dashboard:'Vue d’ensemble de votre exploitation', fermes:'Gestion de vos exploitations, parcelles et cultures',
    diagnostic:'Détection et identification des maladies des cultures par IA',
    irrigation:'Estimation des besoins en eau et planification des irrigations',
    meteo:'Conditions météorologiques et prévisions pour vos cultures',
    capteurs:'Suivi des mesures et des données enregistrées sur vos parcelles'
  };
  readonly router = inject(Router);
  readonly sections = sections;
  readonly dashboardGroup = signal('');
  readonly dashboardNav = [
    {title:'Tableau de bord', icon:'home', route:'tableau-de-bord', children:[]},
    {title:'Exploitations & Parcelles', icon:'farm', route:'exploitations', children:['exploitations','parcelles','cultures','interventions']},
    {title:'Capteurs & Données', icon:'sensor', route:'capteurs', children:['capteurs','supervision','mesures','sources']},
    {title:'Diagnostic des maladies', icon:'leaf', route:'diagnostic', children:[]},
    {title:'Irrigation intelligente', icon:'water', route:'irrigation', children:[]},
    {title:'Météo & Prévisions', icon:'weather', route:'meteo', children:[]},
    {title:'Autres modèles IA', icon:'ai', route:'simulation', children:['simulation','recalcul','previsions-irrigation']},
    {title:'Analyses & Rapports', icon:'chart', route:'mesures', children:[]},
    {title:'Administration', icon:'admin', route:'sources', children:['sources','exploitations']}
  ];
  readonly findPage = findPage;
  readonly current = signal(findPage('tableau-de-bord'));
  readonly farmDirectory = computed(() => ['exploitations','ferme','parcelles','parcelle','parcelle-saine','cultures'].includes(this.current()?.slug ?? ''));
  readonly illustratedShell = computed(() => this.current()?.slug === 'tableau-de-bord' || this.farmDirectory());
  readonly expanded = signal('dashboard');
  readonly menu = signal<'profile' | 'alerts' | 'help' | 'language' | null>(null);
  readonly search = signal('');
  readonly collapsed = signal(false);

  constructor() {
    this.router.events.subscribe(event => {
      if (event instanceof NavigationEnd) {
        const page = findPage(event.urlAfterRedirects.split(/[/?#]/)[1]);
        this.current.set(page);
        this.expanded.set(page?.group ?? '');
        this.menu.set(null);
        this.search.set('');this.crops.query.set('');
        this.dashboardGroup.set(['exploitations','ferme','parcelles','parcelle','parcelle-saine','cultures'].includes(page?.slug ?? '') ? 'farm' : '');
      }
    });
  }

  visiblePages(section: typeof sections[number]): string[] {
    const primary: Record<string,string[]> = {
      fermes:['exploitations','parcelles','cultures','interventions'],
      capteurs:['supervision','mesures','sources'],
      irrigation:['irrigation','planification','irrigations'],
      meteo:['meteo','alertes','historique-meteo']
    };
    return primary[section.id] ?? section.slugs;
  }

  activeParent(slug: string): boolean {
    const parents: Record<string,string> = {
      'parcelle-saine':'parcelles',parcelle:'parcelles',ferme:'exploitations',
      simulation:'supervision',capteurs:'supervision',recalcul:'irrigation',
      'previsions-irrigation':'irrigation','evolution-meteo':'meteo'
    };
    return parents[this.current()?.slug ?? ''] === slug;
  }

  get results() {
    const query = this.search().trim().toLocaleLowerCase('fr');
    return query ? pages.filter(page => page.label.toLocaleLowerCase('fr').includes(query)) : [];
  }

  toggleSidebar(): void {
    this.collapsed.update(value => !value);
  }

  toggleMenu(menu: 'profile' | 'alerts' | 'help' | 'language'): void {
    this.menu.update(value => value === menu ? null : menu);
  }
}



