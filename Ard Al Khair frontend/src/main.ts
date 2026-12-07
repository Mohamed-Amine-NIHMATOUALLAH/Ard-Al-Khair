import { bootstrapApplication } from '@angular/platform-browser';
import { provideRouter, Routes, withInMemoryScrolling } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { AppComponent } from './app/app.component';
import { pages } from './app/pages';

import { loadPage } from './app/page-components';
import { authInterceptor } from './app/core/auth.interceptor';
import { AuthCallbackComponent } from './app/core/auth-callback.component';

const routes: Routes = [
  {path: 'auth/callback', title: 'Connexion | ARD AL KHAIR', component: AuthCallbackComponent},
  ...pages.map(page => ({path: page.slug, title: page.label + ' | ARD AL KHAIR', data: {page}, loadComponent: loadPage[page.slug]})),
  {path: '', pathMatch: 'full', redirectTo: 'tableau-de-bord'},
  {path: '**', redirectTo: 'tableau-de-bord'}
];
void bootstrapApplication(AppComponent, {providers: [provideHttpClient(withInterceptors([authInterceptor])), provideRouter(routes, withInMemoryScrolling({scrollPositionRestoration: 'top'}))]});

