import { Component } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { ScreenComponent } from '../../screen/screen.component';

import { RouterLink } from '@angular/router';
import { LocalizePipe } from '../../localize.pipe';
import { runtimePanelEnabled } from '../../runtime';

@Component({
  standalone: true,
  imports: [ScreenComponent, NgTemplateOutlet, RouterLink, LocalizePipe],
  templateUrl: './alertes.component.html',
  styleUrl: '../meteo/parcel-insights.scss'
})
export class AlertesComponent { readonly preview = runtimePanelEnabled; }
