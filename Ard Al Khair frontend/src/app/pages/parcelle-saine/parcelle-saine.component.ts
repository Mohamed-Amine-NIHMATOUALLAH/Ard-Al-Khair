import { StandardSelectDirective } from '../../standard-select.directive';
import { SoilFormComponent } from '../ferme/soil-form.component';
import { LocalizePipe } from '../../localize.pipe';
import { Component, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ParcelleComponent } from '../parcelle/parcelle.component';
import { farmScreens } from '../../screen/farm-data';
import { HealthOverviewComponent } from './health-overview.component';

@Component({standalone:true,imports:[StandardSelectDirective,SoilFormComponent,LocalizePipe,RouterLink,FormsModule,HealthOverviewComponent],templateUrl:'./parcelle-saine.component.html',styleUrls:['../parcelle/parcelle.component.scss','./parcelle-saine.component.scss']})
export class ParcelleSaineComponent extends ParcelleComponent {
  readonly healthTabs=farmScreens['parcelle-saine'].tabs??[];
  readonly healthIcons=['','sensors','diagnostic','irrigation','history'];
  private readonly router=inject(Router);
  private readonly routes=['','capteurs','diagnostic','irrigation','interventions'];
  selectTab(index:number){if(index>0)void this.router.navigate(['/',this.routes[index]]);}
}
