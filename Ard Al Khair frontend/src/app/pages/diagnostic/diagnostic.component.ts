import { Component } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { ScreenComponent } from '../../screen/screen.component';

@Component({
  standalone: true,
  imports: [ScreenComponent, NgTemplateOutlet],
  templateUrl: './diagnostic.component.html'
})
export class DiagnosticComponent {}
