import { Component, input } from '@angular/core';

const paths: Record<string, string> = {
  House: 'M3 10l9-7 9 7v10H3z M9 20v-7h6v7',
  Sprout: 'M12 21v-9 M12 14C5 14 3 10 3 5c6 0 9 3 9 9z M12 11c0-5 4-8 9-8 0 5-4 8-9 8z',
  Leaf: 'M4 20l11-11 M5 16C1 8 11 3 21 3c0 10-5 19-13 16z',
  Droplet: 'M12 2C9 7 5 11 5 15a7 7 0 0 0 14 0c0-4-4-8-7-13z M8 15a4 4 0 0 0 4 4',
  CloudSun: 'M5 7h.01 M12 1v2 M20 4l-2 2 M4 4l2 2 M8 10a5 5 0 1 1 10 0 M6 20a4 4 0 1 1 1-8 6 6 0 0 1 10 2 3 3 0 1 1 1 6z',
  Radio: 'M12 9a3 3 0 1 0 0 6 3 3 0 1 0 0-6 M6 6a8 8 0 0 0 0 12 M18 6a8 8 0 0 1 0 12 M3 3a12 12 0 0 0 0 18 M21 3a12 12 0 0 1 0 18',
  Pin: 'M12 22s7-7 7-13a7 7 0 1 0-14 0c0 6 7 13 7 13z M12 6a3 3 0 1 0 0 6 3 3 0 1 0 0-6',
  Menu: 'M3 6h18 M3 12h18 M3 18h18',
  Search: 'M10 4a6 6 0 1 0 0 12 6 6 0 1 0 0-12 M15 15l5 5',
  Shield: 'M12 2l8 3v6c0 5-3 8-8 11-5-3-8-6-8-11V5z M8 12l3 3 5-6',
  LogOut: 'M10 4H4v16h6 M9 12h12 M17 8l4 4-4 4',
  User: 'M12 3a4 4 0 1 0 0 8 4 4 0 1 0 0-8 M4 21v-2a8 8 0 0 1 16 0v2z',
  Bell: 'M4 17h16l-2-3V9a6 6 0 1 0-12 0v5z M10 21h4',
  Help: 'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20 M9 9a3 3 0 1 1 4 3l-1 2 M12 17h.01',
  Chevron: 'M6 9l6 6 6-6',
  Chart: 'M3 3v18h18 M6 15l5-5 4 3 5-7',
  Table: 'M3 4h18v16H3z M3 9h18 M3 14h18 M9 9v11',
  Calendar: 'M3 5h18v16H3z M3 10h18 M8 2v6 M16 2v6',
  Plus: 'M12 4v16 M4 12h16',
  Alert: 'M12 3l10 18H2z M12 9v5 M12 17h.01',
  Check: 'M4 12l5 5L20 6',
  Clock: 'M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20 M12 6v6l4 2',
  Upload: 'M12 16V3 M7 8l5-5 5 5 M4 14v6h16v-6',
  Filter: 'M3 4h18l-7 8v6l-4 2v-8z',
  Settings: 'M12 2l2 4 4-1 1 4 3 3-3 3-1 4-4-1-2 4-2-4-4 1-1-4-3-3 3-3 1-4 4 1z M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6'
};

@Component({
  selector: 'app-icon',
  template: '<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.65" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path [attr.d]="path" /></svg>',
  styles: [':host {display:inline-flex;vertical-align:middle;align-items:center;justify-content:center} svg{width:1em;height:1em}']
})
export class IconComponent {
  readonly name = input.required<string>();
  get path(): string { return paths[this.name()] ?? paths['Leaf']; }
}
