import { inject, Pipe, PipeTransform } from '@angular/core';
import { DashboardLanguage } from './dashboard-language';

@Pipe({name: 'localize', standalone: true, pure: false})
export class LocalizePipe implements PipeTransform {
  private readonly language = inject(DashboardLanguage);
  transform(value: unknown): unknown {
    return typeof value === 'string' ? this.language.text(value) : value;
  }
}