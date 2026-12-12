import { inject } from '@angular/core';
import { bootstrapApplication } from '@angular/platform-browser';
import { provideRouter, Routes, withInMemoryScrolling } from '@angular/router';
import { BusinessShellComponent } from './app/business-shell.component';
import { AppComponent } from './app/app.component';
import { pages } from './app/pages';
import { loadPage } from './app/page-components';
import { OidcCallbackComponent } from './app/oidc-callback.component';
import { AdditionalPageComponent } from './app/additional-page.component';
import { additionalPages } from './app/additional-pages';
import { accessAuthGuard, workspaceRoleGuard } from './app/access-auth.guard';
import { PublicLayoutComponent } from './app/public-layout.component';
import { workspacePage } from './app/role-workspace-layout';
import { runtimeProviders } from './app/runtime';
import { SessionContext } from './app/session-context';

const routes: Routes = [
  {path:'auth/callback',component:OidcCallbackComponent},
  ...additionalPages.filter(page => page.public && page.kind !== 'system')
    .map(page => ({
      path:page.slug,title:page.label+' | ARD AL KHAIR',component:PublicLayoutComponent,
      children:[{path:'',data:{page},component:AdditionalPageComponent}]
    })),
  ...additionalPages.filter(page => page.public && page.kind === 'system')
    .map(page => ({path:page.slug,title:page.label+' | ARD AL KHAIR',data:{page},component:AdditionalPageComponent})),
  {
    path:'',pathMatch:'full',
    redirectTo:() => {
      const session = inject(SessionContext);
      return session.verify().then(() => session.dashboard());
    }
  },
  {
    path:'',component:BusinessShellComponent,canActivateChild:[accessAuthGuard,workspaceRoleGuard],
    children:[
      ...pages.map(page => ({
        path:page.slug,title:page.label+' | ARD AL KHAIR',data:{page,requiredRole:'AGRICULTEUR'},loadComponent:loadPage[page.slug]
      })),
      ...additionalPages.filter(page => !page.public).map(workspacePage).map(page => ({
        path:page.slug,title:page.label+' | ARD AL KHAIR',data:{page,requiredRole:page.role},
        loadComponent:page.group === 'advisor' ?
          () => import('./app/advisor-workspace.component').then(module => module.AdvisorWorkspaceComponent) :
          page.group === 'admin' ?
            () => import('./app/admin-workspace.component').then(module => module.AdminWorkspaceComponent) :
            () => Promise.resolve(AdditionalPageComponent)
      }))
    ]
  },
  {path:'**',redirectTo:'404'}
];

void bootstrapApplication(AppComponent,{
  providers:[provideRouter(routes,withInMemoryScrolling({scrollPositionRestoration:'top'})),...runtimeProviders]
});

