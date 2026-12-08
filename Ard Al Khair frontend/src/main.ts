import { bootstrapApplication } from '@angular/platform-browser';
import { provideRouter, Routes, withInMemoryScrolling } from '@angular/router';
import { BusinessShellComponent } from './app/business-shell.component';
import { AppComponent } from './app/app.component';
import { pages } from './app/pages';

import { loadPage } from './app/page-components';
import { OidcCallbackComponent } from './app/oidc-callback.component';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpInterceptorFn } from '@angular/common/http';

const accessAuthInterceptor: HttpInterceptorFn = (request, next) => {
  const token = sessionStorage.getItem('ard_access_token');
  const url = new URL(request.url, location.origin);
  const internal = url.origin === location.origin && url.pathname.startsWith('/api/v1/');
  return next(token && internal ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request);
};

const routes: Routes = [
  {path: 'auth/callback', component: OidcCallbackComponent},
  {path:'', component:BusinessShellComponent, children: [
  ...pages.map(page => ({path: page.slug, title: page.label + ' | ARD AL KHAIR', data: {page}, loadComponent: loadPage[page.slug]})),
  {path: '', pathMatch: 'full', redirectTo: 'tableau-de-bord'}]},
  {path: '**', redirectTo: 'tableau-de-bord'}
];
void bootstrapApplication(AppComponent, {providers: [provideRouter(routes, withInMemoryScrolling({scrollPositionRestoration: 'top'})), provideHttpClient(withInterceptors([accessAuthInterceptor]))]});

