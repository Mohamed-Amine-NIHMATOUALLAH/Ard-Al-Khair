import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { LayoutState } from './layout-state';
import { IconComponent } from './icon.component';
import { NgTemplateOutlet } from '@angular/common';
import { DashboardSearchComponent } from './dashboard-search.component';
@Component({selector:'header[akHeader]', standalone:true, imports:[RouterLink, NgTemplateOutlet, IconComponent, DashboardSearchComponent], templateUrl:'./header.component.html'})
export class HeaderComponent { readonly ui=inject(LayoutState); }
