import { Component, effect, inject, ViewEncapsulation } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { HeaderComponent } from './header.component';
import { SidebarComponent } from './sidebar.component';
import { LayoutState } from './layout-state';
import { PersonalAccountComponent } from './personal-account.component';
import { WorkspaceStateService } from './workspace-state.service';
@Component({selector:'app-business-shell',standalone:true,imports:[RouterOutlet,SidebarComponent,HeaderComponent,PersonalAccountComponent],
  host:{'(document:pointerdown)':'ui.outside($event)','(document:focusin)':'ui.outside($event)','(document:keydown.escape)':'ui.escape($event)'},
  templateUrl:'./business-shell.component.html',styleUrl:'./role-shell-context.scss',encapsulation:ViewEncapsulation.None})
export class BusinessShellComponent { readonly ui=inject(LayoutState);
  readonly workspace=inject(WorkspaceStateService);
  constructor() {
    this.workspace.load();
    effect(onCleanup => {
      const root = document.documentElement;
      const oldLang = root.lang, oldDir = root.dir;
      root.lang = this.ui.i18n.selected();
      root.dir = this.ui.i18n.direction();
      onCleanup(() => {root.lang = oldLang; root.dir = oldDir;});
    });
  }
}
