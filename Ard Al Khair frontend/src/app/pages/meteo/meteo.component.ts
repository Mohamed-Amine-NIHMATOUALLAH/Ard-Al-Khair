import { Component } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { ScreenComponent } from '../../screen/screen.component';

import { runtimePanelEnabled } from '../../runtime';
import { WeatherLiveComponent } from '../meteo/weather-live.component';

@Component({
  standalone: true,
  imports: [ScreenComponent, NgTemplateOutlet, WeatherLiveComponent],
  templateUrl: './meteo.component.html'
})
export class MeteoComponent { readonly preview = runtimePanelEnabled; }
