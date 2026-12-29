import { HttpErrorResponse, HttpInterceptorFn, provideHttpClient, withInterceptors } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { OidcAuthService } from './oidc-auth.service';
import { SessionContext } from './session-context';

export const runtimePanelEnabled = false;

@Component({selector:'app-runtime-panel',standalone:true,template:''})
export class RuntimePanelComponent {}

const accessInterceptor: HttpInterceptorFn = (request,next) => {
  const auth = inject(OidcAuthService);
  const session = inject(SessionContext);
  const target = new URL(request.url,location.origin);
  const token = auth.authenticated ? auth.accessToken : null;
  if (!token || target.origin !== location.origin || !target.pathname.startsWith('/api/v1/')) return next(request);
  return next(request.clone({setHeaders:{Authorization:`Bearer ${token}`}})).pipe(catchError(error => {
    if (error instanceof HttpErrorResponse && error.status === 401 && target.pathname === '/api/v1/accounts/me') session.expire(token);
    return throwError(() => error);
  }));
};

export const runtimeProviders = [provideHttpClient(withInterceptors([accessInterceptor]))];
