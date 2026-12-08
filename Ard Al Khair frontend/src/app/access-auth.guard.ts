import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { OidcAuthService } from './oidc-auth.service';
export const accessAuthGuard: CanActivateFn = () => { const auth=inject(OidcAuthService); if(auth.authenticated)return true; void auth.login(); return inject(Router).parseUrl('/tableau-de-bord'); };
