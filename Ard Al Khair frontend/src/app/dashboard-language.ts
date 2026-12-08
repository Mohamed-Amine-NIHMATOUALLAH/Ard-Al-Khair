import { computed, Injectable, signal } from '@angular/core';
import fr from './locales/fr.json';
import ar from './locales/ar.json';
import en from './locales/en.json';

export const languages = [
  {code: 'fr', name: 'Français'}, {code: 'ar', name: 'العربية'}, {code: 'en', name: 'English'}
] as const;
export type Language = typeof languages[number]['code'];
const dictionaries: Record<Language, typeof fr> = {fr, ar, en};
const preference = 'ard-al-khair.language';
function savedLanguage(): Language {
  try { return languages.find(l => l.code === localStorage.getItem(preference))?.code ?? 'fr'; }
  catch { return 'fr'; }
}
@Injectable({providedIn: 'root'})
export class DashboardLanguage {
  readonly selected = signal<Language>(savedLanguage());
  readonly direction = computed(() => this.selected() === 'ar' ? 'rtl' : 'ltr');
  text(key: string | undefined): string {
    return key ? dictionaries[this.selected()][key as keyof typeof fr] ?? key : '';
  }
  select(code: Language) {
    this.selected.set(code);
    try { localStorage.setItem(preference, code); } catch { /* Preference stays available for this session. */ }
  }
}