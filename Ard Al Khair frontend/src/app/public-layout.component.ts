import { Component, HostListener } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AdditionalLanguageService } from './additional-language.service';

@Component({
  selector: 'app-public-layout',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './public-layout.component.html',
  styleUrls: ['./public-layout.component.scss','./public-identity.scss']
})
export class PublicLayoutComponent {
  menuOpen = false;
  languageOpen = false;
  constructor(readonly language: AdditionalLanguageService) {}
  closeMenu(): void { this.menuOpen = false; }
  toggleLanguage(): void { this.languageOpen = !this.languageOpen; }
  chooseLanguage(value: 'fr'|'ar'|'en'): void { this.language.select(value); this.languageOpen = false; }
  @HostListener('document:click', ['$event']) closeLanguage(event: Event): void { const target = event.target as HTMLElement; if (!target.closest('.language-picker')) this.languageOpen = false; }
  @HostListener('document:keydown.escape') escapeLanguage(): void { this.languageOpen = false; }
}
