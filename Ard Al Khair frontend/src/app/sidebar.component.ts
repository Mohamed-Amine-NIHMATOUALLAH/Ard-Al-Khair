import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LayoutState } from './layout-state';
import { IconComponent } from './icon.component';
@Component({selector:'aside[akSidebar]', standalone:true, imports:[RouterLink, IconComponent], templateUrl:'./sidebar.component.html'})
export class SidebarComponent { readonly ui=inject(LayoutState); }
