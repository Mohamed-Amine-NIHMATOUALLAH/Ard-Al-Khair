import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { Component, inject, Injectable, OnInit } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { of, throwError } from 'rxjs';
import { AccessRole } from './access-service';
import { ADDITIONAL_PAGE_PREVIEW } from './additional-page.component';
import { OidcAuthService } from './oidc-auth.service';
import { accessRoles, SESSION_IDENTITY_SOURCE, SessionContext, SessionIdentitySource } from './session-context';

export const runtimePanelEnabled = true;
type Fixture = AccessRole | 'MULTI' | 'NONE';
const fixtureKey = 'ard-al-khair.preview-fixture';
const isLoopback = () => ['127.0.0.1','localhost','[::1]'].includes(location.hostname);
const labels: Record<Fixture,string> = {
  AGRICULTEUR:'Agriculteur', CONSEILLER_AGRICOLE:'Conseiller agricole',
  ADMINISTRATEUR:'Administrateur', MULTI:'Conseiller + Administrateur', NONE:'Sans session'
};

@Injectable()
class PreviewIdentity implements SessionIdentitySource {
  readonly mode = 'preview';
  private current: Fixture = this.initial();
  get fixture() { return this.current; }

  private initial(): Fixture {
    if (!isLoopback()) return 'NONE';
    try {
      const stored = sessionStorage.getItem(fixtureKey);
      if (stored && Object.hasOwn(labels,stored)) return stored as Fixture;
    } catch { /* Initial fixture remains available. */ }
    return 'AGRICULTEUR';
  }
  choose(fixture: Fixture) {
    if (!isLoopback() || !Object.hasOwn(labels,fixture)) return;
    this.current = fixture;
    try { sessionStorage.setItem(fixtureKey,fixture); } catch { /* In memory. */ }
  }
  credential() {
    if (this.current === 'NONE' || !isLoopback()) return null;
    return 'preview-context:'+this.current;
  }
  clear() { this.choose('NONE'); }

  read() {
    if (this.current === 'NONE' || !isLoopback()) return throwError(() => new Error('Prévisualisation locale indisponible.'));
    const roles: AccessRole[] = this.current === 'MULTI' ? ['CONSEILLER_AGRICOLE','ADMINISTRATEUR'] : [this.current];
    const role = roles[0];
    const identity = role === 'AGRICULTEUR' ? {prenom:'Mohamed',nom:'Amine'} :
      {prenom:'Démo',nom:this.current === 'MULTI' ? 'Multi-rôle' : role === 'ADMINISTRATEUR' ? 'Administrateur' : 'Conseiller'};
    return of({
      profile:{id:'fixture-'+this.current,role,statut:'ACTIF' as const,creeLe:'',modifieLe:'',profil:identity,version:0},
      roles, permissions:[]
    });
  }
}

@Component({
  selector:'app-runtime-panel',
  standalone:true,
  imports:[RouterLink],
  template:`
    <div class="preview-notice">
      <strong>PRÉVISUALISATION — DONNÉES FICTIVES — AUCUNE ACTION RÉELLE</strong>
      @if(local){
        <label>Contexte fictif
          <select [value]="identity.fixture" (change)="select($any($event.target).value)">
            @for(fixture of fixtures; track fixture){<option [value]="fixture">{{labels[fixture]}}</option>}
          </select>
        </label>
        <a routerLink="/accueil">Espace public</a>
        @if(session.activeRole()){<a [routerLink]="session.dashboard()">Espace privé</a>}
      }
    </div>
  `,
  styles:[`
    :host {display:block}
    .preview-notice {display:flex;align-items:center;justify-content:center;flex-wrap:wrap;gap:6px 16px;padding:5px 10px;background:#fff3da;color:#634509;font:600 13px/1.4 Arial,sans-serif;text-align:center}
    label {display:inline-flex;align-items:center;gap:6px}
    select {max-inline-size:180px;min-block-size:28px;border:1px solid #af9357;border-radius:6px;padding-inline:5px;color:#493200;background:#fff}
    a {text-decoration:underline;color:inherit}
    a:focus-visible,select:focus-visible {outline:2px solid #14602e;outline-offset:2px}
  `]
})
export class RuntimePanelComponent implements OnInit {
  readonly local = isLoopback();
  readonly identity = inject(PreviewIdentity);
  readonly session = inject(SessionContext);
  readonly fixtures: Fixture[] = [...accessRoles,'MULTI','NONE'];
  readonly labels = labels;
  private readonly router = inject(Router);
  ngOnInit() { void this.session.verify(); }

  async select(fixture: Fixture) {
    this.identity.choose(fixture);
    this.session.reset();
    await this.session.verify();
    await this.router.navigateByUrl(this.session.dashboard());
  }
}

export const runtimeProviders = [
  PreviewIdentity,
  {provide:SESSION_IDENTITY_SOURCE,useExisting:PreviewIdentity},
  {provide:ADDITIONAL_PAGE_PREVIEW,useValue:true},
  {provide:OidcAuthService,useFactory:() => {
    const fixture = inject(PreviewIdentity);
    const session = inject(SessionContext);
    const router = inject(Router);
    return {
      authenticated:false,
      login:async () => {},
      callback:async () => { throw new Error('OIDC indisponible en prévisualisation.'); },
      logout:() => { fixture.clear();session.reset();void router.navigateByUrl('/accueil'); }
    };
  }},
  provideHttpClient(withInterceptors([() => throwError(() => new Error('Requête HTTP indisponible en prévisualisation.'))]))
];
