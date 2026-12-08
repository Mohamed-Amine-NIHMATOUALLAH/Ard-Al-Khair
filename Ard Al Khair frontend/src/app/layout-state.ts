import { computed, DestroyRef, inject, Injectable, signal } from '@angular/core';
import { NavigationEnd, Router } from '@angular/router';
import { findPage } from './pages';
import { navigation } from './navigation';
import { DashboardLanguage, Language, languages } from './dashboard-language';
import { Account } from './account';
import { AccountPanel, accountActions } from './personal-account.component';
@Injectable({providedIn:'root'})
export class LayoutState {
  readonly i18n = inject(DashboardLanguage);
  readonly accountActions = accountActions;
  readonly panel = signal<AccountPanel | null>(null);
  openPanel(key: AccountPanel) { this.menu.set(null); this.panel.set(key); }
  closePanel() { this.panel.set(null); document.querySelector<HTMLElement>('[data-trigger="profile"]')?.focus(); }
  readonly account = inject(Account);
  readonly languages = languages;
  readonly fallbackAvatar = 'assets/images/account/avatar.svg';
  readonly failedPhoto = signal<string | null>(null);
  readonly avatar = computed(() => {
    const url = this.account.profile().photoUrl;
    return url && url !== this.failedPhoto() ? url : this.fallbackAvatar;
  });

  label(key: string | undefined) { return this.i18n.text(key); }

  selectLanguage(code: Language) {
    this.i18n.select(code);
    this.menu.set(null);
    document.querySelector<HTMLElement>('[data-trigger="language"]')?.focus();
  }

  languageKeys(event: KeyboardEvent) {
    const buttons = Array.from(document.querySelectorAll<HTMLButtonElement>('.language-options button'));
    const index = buttons.indexOf(document.activeElement as HTMLButtonElement);
    if (!buttons.length || !['ArrowDown','ArrowUp','Home','End'].includes(event.key)) return;
    event.preventDefault();
    const next = event.key === 'Home' ? 0 : event.key === 'End' ? buttons.length - 1 :
      (index + (event.key === 'ArrowUp' ? -1 : 1) + buttons.length) % buttons.length;
    buttons[next].focus();
  }

  openLanguage() {
    this.toggleMenu('language');
    if (this.menu() === 'language') requestAnimationFrame(() =>
      document.querySelector<HTMLElement>('.language-options [aria-checked="true"]')?.focus());
  }

  readonly findPage = findPage;
  readonly current = signal(findPage('tableau-de-bord'));
  readonly menu = signal<'profile' | 'alerts' | 'help' | 'language' | null>(null);

  readonly router = inject(Router);
  readonly dashboardNav = navigation;
  readonly noticeCount = 3;
  readonly dashboardGroup = signal('');
  readonly collapsed = signal(matchMedia('(min-width:768px) and (max-width:1023px)').matches);
  readonly drawerOpen = signal(false);
  readonly compact = signal(matchMedia('(max-width:767px)').matches);
  readonly rail = computed(() => !this.compact() && this.collapsed());
  readonly hint = signal<{label:string;top:number;left:number}|null>(null);
  readonly activeIcon = computed(() => {
    const slug=this.current()?.slug;
    if (['ferme','parcelle','parcelle-saine'].includes(slug??'')) return 'farm';
    return navigation.find(item=>item.route===slug)?.icon ?? navigation.find(item=>item.children.includes(slug??''))?.icon;
  });
  readonly headerIcon = computed(() => 'assets/images/dashboard/'+(this.current()?.slug==='tableau-de-bord'?'header-home':'nav-'+this.activeIcon())+'.png');
  closeDrawer() {
    if (!this.drawerOpen()) return;
    this.drawerOpen.set(false);
    requestAnimationFrame(()=>document.querySelector<HTMLElement>('.nav-toggle')?.focus());
  }
  sidebarClick(event: MouseEvent) {
    if (event.target instanceof Element && event.target.closest('a[href]')) this.closeDrawer();
  }
  drawerTab(event: Event) {
    if (!this.drawerOpen() || !(event instanceof KeyboardEvent)) return;
    const nodes = Array.from(document.querySelectorAll<HTMLElement>('.sidebar button,.sidebar a[href]'))
      .filter(node => !node.closest('[inert]') && node.getClientRects().length);
    const first = nodes[0], last = nodes.at(-1);
    if (event.shiftKey && document.activeElement === first) {event.preventDefault();last?.focus();}
    if (!event.shiftKey && document.activeElement === last) {event.preventDefault();first?.focus();}
  }
  showHint(target: HTMLElement, label: string) {
    if (!this.rail()) return;
    const box = target.getBoundingClientRect();
    this.hint.set({label, top: box.top + box.height / 2, left: this.i18n.direction() === 'rtl' ? box.left - 16 : box.right + 16});
  }

  expandGroup(icon: string) {
    this.collapsed.set(false);
    this.hint.set(null);
    this.dashboardGroup.set(icon);
    requestAnimationFrame(() => document.getElementById('toggle-' + icon)?.focus());
  }

  accountTab(event: Event) {
    const menu = this.menu();
    if (!menu || menu === 'language' || !(event instanceof KeyboardEvent)) return;
    const trigger = document.querySelector<HTMLElement>('[data-trigger="' + menu + '"]');
    const first = document.querySelector<HTMLElement>('.account-popover a, .account-popover button');
    if (event.target === trigger && !event.shiftKey) {
      event.preventDefault();
      requestAnimationFrame(() => document.querySelector<HTMLElement>('.account-popover a, .account-popover button')?.focus());
    } else if (event.target === first && event.shiftKey) {
      event.preventDefault();
      trigger?.focus();
    }
  }

  outside(event: Event) {
    if (!(event.target instanceof Element)) return;
    if (this.menu() === 'language' && !event.target.closest('.language-picker')) this.menu.set(null);
    if (this.menu() && !event.target.closest('.account')) this.menu.set(null);
  }

  escape(event: Event) {
    if (this.panel()) return;
    if (this.drawerOpen()) { this.closeDrawer(); event.preventDefault(); return; }
    const menu = this.menu();
    if (menu) {
      this.menu.set(null);
      document.querySelector<HTMLElement>('[data-trigger="' + menu + '"]')?.focus();
    } else if (this.hint()) {
      this.hint.set(null);
    } else if (this.dashboardGroup()) {
      const id = this.dashboardGroup();
      this.dashboardGroup.set('');
      document.getElementById('toggle-' + id)?.focus();
    } else return;
    event.preventDefault();
  }

  constructor() {
    if (sessionStorage.getItem('ard_access_token')) this.account.loadFromBackend();
    const mobile=matchMedia('(max-width:767px)'), tablet=matchMedia('(min-width:768px) and (max-width:1023px)');
    const resize=()=>{this.compact.set(mobile.matches);this.collapsed.set(tablet.matches);this.drawerOpen.set(false);this.hint.set(null);};
    mobile.addEventListener('change',resize);tablet.addEventListener('change',resize);
    inject(DestroyRef).onDestroy(()=>{mobile.removeEventListener('change',resize);tablet.removeEventListener('change',resize);});
    this.router.events.subscribe(event => {
      if (event instanceof NavigationEnd) {
        let node=this.router.routerState.snapshot.root;
        while(node.firstChild) node=node.firstChild;
        this.current.set(node.data['page']);
        this.closeDrawer();this.hint.set(null);this.panel.set(null);this.menu.set(null);
        const group=navigation.find(item=>item.icon===this.activeIcon());
        this.dashboardGroup.set(group?.children.length?group.icon:'');

      }
    });
  }

  toggleSidebar(): void {
    this.hint.set(null);
    if(this.compact()){this.drawerOpen.set(!this.drawerOpen());if(this.drawerOpen())requestAnimationFrame(()=>document.querySelector<HTMLElement>('.sidebar .logo')?.focus());return;}
    this.collapsed.update(value => !value);
  }

  toggleMenu(menu: 'profile' | 'alerts' | 'help' | 'language'): void {
    this.menu.update(value => value === menu ? null : menu);
  }
}
