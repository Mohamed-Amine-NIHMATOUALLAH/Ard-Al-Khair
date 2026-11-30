import { Component, inject } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { ParcelleComponent } from '../parcelle/parcelle.component';
import { farmScreens } from '../../screen/farm-data';
import { HealthOverviewComponent } from './health-overview.component';

@Component({standalone:true,imports:[RouterLink,FormsModule,HealthOverviewComponent],templateUrl:'./parcelle-saine.component.html',styleUrls:['../parcelle/parcelle.component.scss','./parcelle-saine.component.scss']})
export class ParcelleSaineComponent extends ParcelleComponent {
  readonly healthTabs=farmScreens['parcelle-saine'].tabs??[];
  readonly healthIcons=['','sensors','diagnostic','irrigation','history'];
  private readonly router=inject(Router);
  private readonly routes=['','capteurs','diagnostic','irrigation','interventions'];
  selectTab(index:number){if(index>0)void this.router.navigate(['/',this.routes[index]]);}
}
