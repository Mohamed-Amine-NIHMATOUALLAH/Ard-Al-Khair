import { HttpErrorResponse } from '@angular/common/http';
import { firstValueFrom, timeout } from 'rxjs';
import { AccessService } from './access-service';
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
  private readonly access = inject(AccessService);
  constructor(route:ActivatedRoute, router:Router){
    const params=route.snapshot.queryParamMap, code=params.get('code');
    if(!code){this.failed.set(true);return;}
    void this.auth.callback(code,params.get('state')).then(async (requested) => {
      let result = await this.session.verify(true);
      if (result.status === 'denied') {
        try {
          if (await this.canCompleteRegistration()) {
            await firstValueFrom(this.access.register().pipe(timeout(15000)));
            result = await this.session.verify(true);
          }
        } catch {
          await router.navigateByUrl('/503',{replaceUrl:true});
          return;
        }
      }
      const destination = result.status === 'active' && result.role ?
        safeReturnTo(requested,result.role) ?? this.session.dashboard() :
        result.status === 'denied' ? '/403' : result.status === 'unavailable' ? '/503' : '/401';
      await router.navigateByUrl(destination,{replaceUrl:true});
    }).catch(()=>this.failed.set(true));
  }

  private async canCompleteRegistration(): Promise<boolean> {
    try {
      const account = await firstValueFrom(this.access.registrationStatus().pipe(timeout(10000)));
      return account.statut === 'EN_ATTENTE';
    } catch (error) {
      if (error instanceof HttpErrorResponse && error.status === 404) return true;
      throw error;
    }
  }
}
