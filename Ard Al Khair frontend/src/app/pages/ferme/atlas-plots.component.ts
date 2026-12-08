import { RouterLink } from '@angular/router';
import { LocalizePipe } from '../../localize.pipe';
import { Component, input, output, signal } from '@angular/core';
import { AtlasPlot } from './atlas-data';


@Component({imports:[RouterLink,LocalizePipe],selector:'app-atlas-plots',standalone:true,templateUrl:'./atlas-plots.component.html',styleUrl:'./atlas-plots.component.scss'})
export class AtlasPlotsComponent {
  readonly farmId=input.required<string>();
  readonly plots=input.required<AtlasPlot[]>();readonly count=input.required<number>();
  readonly add=output<void>();readonly show=output<string>();readonly all=output<void>();
  readonly open=signal('');
}
