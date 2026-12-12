import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { OidcAuthService } from './oidc-auth.service';
import { DashboardLanguage } from './dashboard-language';
import { SessionContext } from './session-context';
import { safeReturnTo } from './session-navigation';
@Component({standalone:true,template:`@if(failed()){<p role="alert">{{locale.text('Connexion impossible.')}}</p><button (click)="auth.login()">{{locale.text('Se connecter')}}</button>}@else{<p role="status">{{locale.text('Chargement…')}}</p>}`})
export class OidcCallbackComponent {
  readonly auth=inject(OidcAuthService);
  readonly locale=inject(DashboardLanguage);
  readonly failed=signal(false);
  private readonly session = inject(SessionContext);
  constructor(route:ActivatedRoute, router:Router){
    const params=route.snapshot.queryParamMap, code=params.get('code');
    if(!code){this.failed.set(true);return;}
    void this.auth.callback(code,params.get('state')).then(async (requested) => {
      const result = await this.session.verify(true);
      const destination = result.status === 'active' && result.role ?
        safeReturnTo(requested,result.role) ?? this.session.dashboard() :
        result.status === 'denied' ? '/403' : result.status === 'unavailable' ? '/503' : '/401';
      await router.navigateByUrl(destination,{replaceUrl:true});
    }).catch(()=>this.failed.set(true));
  }
}
