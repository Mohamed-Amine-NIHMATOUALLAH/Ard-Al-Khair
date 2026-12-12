import { AccessRole } from './access-service';
import { additionalPages } from './additional-pages';
import { navigation } from './navigation';
import { pages } from './pages';

export interface NavigationItem {
  title: string;
  icon: string;
  route: string;
  children: readonly string[];
}

const profilePaths = ['profil','parametres','personnalisation','preferences-notifications','securite'];
const commonItems: NavigationItem[] = [
  {title:'Notifications',icon:'sensor',route:'notifications',children:[]},
  {title:'Profil et préférences',icon:'farm',route:'profil',children:profilePaths}
];

export const navigationByRole: Record<AccessRole,readonly NavigationItem[]> = {
  AGRICULTEUR: navigation,
  CONSEILLER_AGRICOLE: [
    {title:'Tableau de bord Conseiller',icon:'home',route:'conseiller',children:[]},
    {title:'Analyses à valider',icon:'leaf',route:'conseiller/analyses',children:[]},
    {title:'Décisions d’irrigation',icon:'water',route:'conseiller/irrigation',children:[]},
    ...commonItems
  ],
  ADMINISTRATEUR: [
    {title:'Tableau de bord Administrateur',icon:'home',route:'administration',children:[]},
    {title:'Gestion des comptes',icon:'admin',route:'administration/comptes',children:[]},
    {title:'Validations de comptes',icon:'leaf',route:'administration/validations',children:[]},
    {title:'Rôles et permissions',icon:'chart',route:'administration/roles',children:[]},
    ...commonItems
  ]
};

export function safeReturnTo(input: string | null, role: AccessRole): string | null {
  if (!input || !/^\/(?!\/)[^\\\u0000-\u001f]*$/.test(input)) return null;
  const slug = input.slice(1).split(/[?#]/,1)[0];
  if (pages.some(page => page.slug === slug)) return role === 'AGRICULTEUR' ? input : null;
  const chunks = slug.split('/');
  const page = additionalPages.find(page => {
    if (page.public) return false;
    const segments = page.slug.split('/');
    return segments.length === chunks.length && segments.every((segment,index) =>
      segment === chunks[index] || (segment === ':id' && /^[\w-]+$/.test(chunks[index])));
  });
  return page && (!page.role || page.role === role) ? input : null;
}
