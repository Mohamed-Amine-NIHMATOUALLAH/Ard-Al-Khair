import { runtimePanelEnabled } from '../../runtime';
import { IrrigationLiveComponent } from '../irrigation/irrigation-live.component';
import { Component } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { ScreenComponent } from '../../screen/screen.component';

@Component({
  standalone: true,
  imports: [IrrigationLiveComponent, ScreenComponent, NgTemplateOutlet],
  templateUrl: './planification.component.html'
})
export class PlanificationComponent { readonly preview = runtimePanelEnabled; }
