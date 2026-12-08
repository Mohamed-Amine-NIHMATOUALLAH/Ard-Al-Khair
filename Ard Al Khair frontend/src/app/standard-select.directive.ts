import { Directive } from '@angular/core';

let sequence = 0;
@Directive({
  selector: 'select[ardPicker]',
  standalone: true,
  host: {
    'class': 'ard-picker',
    '[style.--ard-anchor]': 'anchor',
    '(keydown.escape)': 'escape($event)'
  }
})
export class StandardSelectDirective {
  escape(event:Event){
    if(!CSS.supports('selector(:open)') || (event.currentTarget as HTMLSelectElement).matches(':open'))event.stopPropagation();
  }
  readonly anchor = '--ard-select-' + ++sequence;
}
