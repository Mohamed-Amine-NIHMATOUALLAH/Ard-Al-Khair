import { Component } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { ScreenComponent } from '../../screen/screen.component';

import { runtimePanelEnabled } from '../../runtime';
import { WeatherLiveComponent } from '../meteo/weather-live.component';

@Component({
  standalone: true,
  imports: [ScreenComponent, NgTemplateOutlet, WeatherLiveComponent],
  templateUrl: './evolution-meteo.component.html'
})
export class EvolutionMeteoComponent { readonly preview = runtimePanelEnabled; }
