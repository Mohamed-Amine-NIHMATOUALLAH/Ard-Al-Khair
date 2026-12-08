import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { OidcAuthService } from './oidc-auth.service';
import { DashboardLanguage } from './dashboard-language';
@Component({standalone:true,template:`@if(failed()){<p role="alert">{{locale.text('Connexion impossible.')}}</p><button (click)="auth.login()">{{locale.text('Se connecter')}}</button>}@else{<p role="status">{{locale.text('Chargement…')}}</p>}`})
export class OidcCallbackComponent {
  readonly auth=inject(OidcAuthService);
  readonly locale=inject(DashboardLanguage);
  readonly failed=signal(false);
  constructor(route:ActivatedRoute, router:Router){
    const params=route.snapshot.queryParamMap, code=params.get('code');
    if(!code){this.failed.set(true);return;}
    void this.auth.callback(code,params.get('state')).then(()=>router.navigateByUrl('/tableau-de-bord',{replaceUrl:true})).catch(()=>this.failed.set(true));
  }
}
