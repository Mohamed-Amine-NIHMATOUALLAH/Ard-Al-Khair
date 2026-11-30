import { bootstrapApplication } from '@angular/platform-browser';
import { provideRouter, Routes, withInMemoryScrolling } from '@angular/router';
import { AppComponent } from './app/app.component';
import { pages } from './app/pages';

import { loadPage } from './app/page-components';

const routes: Routes = [
  ...pages.map(page => ({path: page.slug, title: page.label + ' | ARD AL KHAIR', data: {page}, loadComponent: loadPage[page.slug]})),
  {path: '', pathMatch: 'full', redirectTo: 'tableau-de-bord'},
  {path: '**', redirectTo: 'tableau-de-bord'}
];
void bootstrapApplication(AppComponent, {providers: [provideRouter(routes, withInMemoryScrolling({scrollPositionRestoration: 'top'}))]});

