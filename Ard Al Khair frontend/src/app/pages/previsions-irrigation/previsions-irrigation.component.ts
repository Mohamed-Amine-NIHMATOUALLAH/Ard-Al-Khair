import { runtimePanelEnabled } from '../../runtime';
import { IrrigationLiveComponent } from '../irrigation/irrigation-live.component';
import { Component } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { ScreenComponent } from '../../screen/screen.component';

@Component({
  standalone: true,
  imports: [IrrigationLiveComponent, ScreenComponent, NgTemplateOutlet],
  templateUrl: './previsions-irrigation.component.html'
})
export class PrevisionsIrrigationComponent { readonly preview = runtimePanelEnabled; }
