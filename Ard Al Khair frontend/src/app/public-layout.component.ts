import { Component, HostListener, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { OidcAuthService } from './oidc-auth.service';
import { SessionContext } from './session-context';
import { AdditionalLanguageService } from './additional-language.service';

@Component({
  selector: 'app-public-layout',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './public-layout.component.html',
  styleUrls: ['./public-layout.component.scss','./public-identity.scss']
})
export class PublicLayoutComponent {
  readonly session = inject(SessionContext);
  private readonly auth = inject(OidcAuthService);
  menuOpen = false;
  languageOpen = false;
  constructor(readonly language: AdditionalLanguageService) {}
  signIn(event: MouseEvent): void {
    this.closeMenu();
    if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || this.session.preview || this.session.activeRole()) return;
    event.preventDefault();
    void this.auth.login(undefined, undefined, 'auth', this.language.selected()).catch(() => {
      window.location.assign('/connexion');
    });
  }
  closeMenu(): void { this.menuOpen = false; }
  toggleLanguage(): void { this.languageOpen = !this.languageOpen; }
  chooseLanguage(value: 'fr'|'ar'|'en'): void { this.language.select(value); this.languageOpen = false; }
  @HostListener('document:click', ['$event']) closeLanguage(event: Event): void { const target = event.target as HTMLElement; if (!target.closest('.language-picker')) this.languageOpen = false; }
  @HostListener('document:keydown.escape') escapeLanguage(): void { this.languageOpen = false; }
}
