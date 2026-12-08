import { LocalizePipe } from '../../localize.pipe';
import { Component } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { IconComponent } from '../../icon.component';
import { ScreenComponent } from '../../screen/screen.component';

@Component({
  standalone: true,
  imports:[LocalizePipe,ScreenComponent, NgTemplateOutlet, IconComponent],
  styleUrl: './sources.component.scss',
  templateUrl: './sources.component.html'
})
export class SourcesComponent {
  readonly sources = [
    {name:'ERA5-Land', icon:'CloudSun', description:'Données météorologiques (ECMWF)', period:'2019 – 2026', time:'08:30', variables:'Température, humidité de l’air, précipitations, rayonnement', quality:'Bonne'},
    {name:'SMAP', icon:'Radio', description:'Humidité du sol (NASA)', period:'2019 – 2026', time:'08:45', variables:'Humidité du sol (0–5 cm)', quality:'Bonne'},
    {name:'Capteurs virtuels', icon:'Table', description:'Données simulées / rejouées', period:'2020 – 2026', time:'08:50', variables:'Humidité du sol, température, humidité de l’air', quality:'Acceptable'}
  ];
}

