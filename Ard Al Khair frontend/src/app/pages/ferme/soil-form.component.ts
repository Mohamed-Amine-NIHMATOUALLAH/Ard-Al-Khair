import { StandardSelectDirective } from '../../standard-select.directive';
import { Component, input, output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { LocalizePipe } from '../../localize.pipe';
import { Soil, measures, textures, drainages, origins, soilError } from './soil';

@Component({selector:'app-soil-form',standalone:true,imports:[StandardSelectDirective,FormsModule,LocalizePipe],templateUrl:'./soil-form.component.html',styleUrl:'./soil-controls.scss',styles:[`
:host{display:block;min-width:0}fieldset{min-width:0;border:1px solid #d8e3db;border-radius:10px;padding:12px}legend{font-weight:700}label{display:grid;gap:4px;margin:6px 0}input,select{box-sizing:border-box;width:100%;min-width:0;min-height:40px;border:1px solid #abc0ae;border-radius:6px;padding:4px 8px;color:inherit;background:white}.fields{display:grid;grid-template-columns:repeat(auto-fit,minmax(min(155px,100%),1fr));gap:4px 12px}summary{cursor:pointer;padding:8px 0}p{font-size:14px}p[role=alert]{color:#942b19}
`]})
export class SoilFormComponent {
  readonly value=input.required<Soil>();
  readonly changed=output<Soil>();
  readonly fields=measures; readonly textures=Object.entries(textures);readonly origins=Object.entries(origins);readonly drains=Object.entries(drainages);
  readonly error=soilError;
  update<K extends keyof Soil>(key:K, value:Soil[K]){this.changed.emit({...this.value(),[key]:value});}
}