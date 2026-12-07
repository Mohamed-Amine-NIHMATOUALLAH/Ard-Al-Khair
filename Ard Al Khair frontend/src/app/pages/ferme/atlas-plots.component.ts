import { Component, input, output, signal } from '@angular/core';
import { AtlasPlot } from './atlas-data';


@Component({selector:'app-atlas-plots',standalone:true,templateUrl:'./atlas-plots.component.html',styleUrl:'./atlas-plots.component.scss'})
export class AtlasPlotsComponent {
  readonly plots=input.required<AtlasPlot[]>();readonly count=input.required<number>();
  readonly add=output<void>();readonly show=output<string>();readonly all=output<void>();readonly edit=output<string>();readonly remove=output<string>();
  readonly open=signal('');
}
