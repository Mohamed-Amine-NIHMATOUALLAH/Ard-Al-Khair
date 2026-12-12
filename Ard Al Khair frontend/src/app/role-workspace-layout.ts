import { AdditionalPage } from './additional-pages';

const titles = {
  CONSEILLER_AGRICOLE:'Tableau de bord Conseiller',
  ADMINISTRATEUR:'Tableau de bord Administrateur'
} as const;

export function workspacePage(page: AdditionalPage): AdditionalPage {
  if (!page.role || !['advisor','admin'].includes(page.kind)) return page;
  return {...page,label:titles[page.role],title:titles[page.role]};
}

export const sharedHeaderIcons: Readonly<Record<string,string>> = {
  profil:'header-profile',parametres:'nav-admin',personnalisation:'nav-admin',securite:'nav-admin',
  'preferences-notifications':'header-bell',notifications:'header-bell',
  rapports:'nav-chart','historique-activites':'nav-chart',tracabilite:'nav-chart'
};
