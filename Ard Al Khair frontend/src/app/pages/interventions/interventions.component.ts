import { Component } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { InterventionScreenComponent } from './intervention-screen.component';

@Component({
  standalone: true,
  imports: [InterventionScreenComponent, NgTemplateOutlet],
  templateUrl: './interventions.component.html'
})
export class InterventionsComponent {}
