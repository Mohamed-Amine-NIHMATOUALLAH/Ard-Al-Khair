import { Component } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { ScreenComponent } from '../../screen/screen.component';
import { DiagnosticTimelineComponent } from './diagnostic-timeline.component';

@Component({
  standalone: true,
  imports: [ScreenComponent, NgTemplateOutlet, DiagnosticTimelineComponent],
  templateUrl: './diagnostics.component.html'
})
export class DiagnosticsComponent {}
