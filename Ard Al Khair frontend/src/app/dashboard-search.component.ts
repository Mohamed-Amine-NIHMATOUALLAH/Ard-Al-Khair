import { Component, ElementRef, computed, inject, signal, viewChild, viewChildren } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { DashboardLanguage } from './dashboard-language';
import { IconComponent } from './icon.component';
import { pages, sections } from './pages';

function normalize(value: string) {
  return value.normalize('NFD').replace(/\p{M}/gu, '').toLocaleLowerCase().trim();
}

@Component({
  selector: 'app-dashboard-search',
  standalone: true,
  imports: [RouterLink, IconComponent],
  templateUrl: './dashboard-search.component.html',
  host: {
    'class': 'search dashboard-search',
    'role': 'search',
    '(keydown)': 'onKey($event)',
    '(document:pointerdown)': 'closeOutside($event)',
    '(document:focusin)': 'closeOutside($event)'
  }
})
export class DashboardSearchComponent {
  readonly locale = inject(DashboardLanguage);
  readonly query = signal('');
  readonly opened = signal(false);
  readonly input = viewChild.required<ElementRef<HTMLInputElement>>('field');
  readonly links = viewChildren<ElementRef<HTMLAnchorElement>>('link');
  private readonly host = inject(ElementRef<HTMLElement>);
  private readonly router = inject(Router);
  readonly results = computed(() => {
    const needle = normalize(this.query());
    if (!needle) return [];
    return pages.map(page => {
      const section = sections.find(group => group.id === page.group);
      return {slug: page.slug, title: this.locale.text(page.label), category: this.locale.text(section?.title), icon: section?.icon ?? 'Search'};
    }).filter(page => normalize(page.title).includes(needle));
  });

  constructor() {
    this.router.events.pipe(takeUntilDestroyed()).subscribe(event => {
      if (event instanceof NavigationEnd) this.type('');
    });
  }

  type(value: string) {
    this.query.set(value);
    this.opened.set(!!value.trim());
  }

  clear() {
    this.type('');
    this.input().nativeElement.focus();
  }

  closeOutside(event: Event) {
    if (this.opened() && event.target instanceof Node && !this.host.nativeElement.contains(event.target)) this.opened.set(false);
  }

  onKey(event: KeyboardEvent) {
    if (event.isComposing) return;
    if (event.key === 'Escape' && this.opened()) {
      event.preventDefault();
      event.stopPropagation();
      this.input().nativeElement.focus();
      this.opened.set(false);
      return;
    }
    const results = this.results();
    if (!results.length) return;
    if (event.key === 'Enter' && event.target === this.input().nativeElement && this.opened()) {
      event.preventDefault();
      this.clear();
      void this.router.navigate(['/',results[0].slug]);
    }
    if (!['ArrowDown','ArrowUp'].includes(event.key)) return;
    event.preventDefault();
    const index = this.links().findIndex(el => el.nativeElement === event.target);
    const next = index < 0 ? (event.key === 'ArrowDown' ? 0 : results.length - 1) :
      (index + (event.key === 'ArrowDown' ? 1 : -1) + results.length) % results.length;
    this.opened.set(true);
    const link = this.links()[next];
    if (link) link.nativeElement.focus();
    else requestAnimationFrame(() => this.links()[next]?.nativeElement.focus());
  }
}
