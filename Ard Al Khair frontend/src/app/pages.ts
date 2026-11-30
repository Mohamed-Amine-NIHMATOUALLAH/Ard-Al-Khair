export interface Page {
  slug: string;
  title: string;
  label: string;
  description: string;
  group: string;
}

export const pages: readonly Page[] = [
  {
    "slug": "parcelles",
    "title": "Cartographie des parcelles",
    "label": "Cartographie des parcelles",
    "description": "Visualisez, analysez et gérez géographiquement vos parcelles",
    "group": "fermes"
  },
  {
    "slug": "parcelle-saine",
    "title": "Parcelle P-02",
    "label": "Parcelle P-02 — Vue saine",
    "description": "Ferme Al Atlas　 ·　 Superficie : 20,0 ha　 ·　 Culture : Olivier",
    "group": "fermes"
  },
  {
    "slug": "parcelle",
    "title": "Parcelle P-02",
    "label": "Détail de la parcelle",
    "description": "Ferme Al Atlas　 ·　 Superficie : 20,0 ha　 ·　 Culture : Olivier",
    "group": "fermes"
  },
  {
    "slug": "diagnostic",
    "title": "Diagnostic des maladies",
    "label": "Analyser une image",
    "description": "Téléchargez une photo de feuille et obtenez une analyse avec des recommandations",
    "group": "diagnostic"
  },
  {
    "slug": "cultures",
    "title": "Gestion des cultures",
    "label": "Gestion des cultures",
    "description": "Visualisez, gérez et suivez l’état de vos cultures",
    "group": "fermes"
  },
  {
    "slug": "diagnostics",
    "title": "Historique des diagnostics",
    "label": "Historique des diagnostics",
    "description": "Consultez, filtrez et suivez l’ensemble des diagnostics réalisés",
    "group": "diagnostic"
  },
  {
    "slug": "irrigations",
    "title": "Historique des irrigations",
    "label": "Historique des irrigations",
    "description": "Consultez les irrigations réalisées et comparez-les avec les recommandations de l’IA",
    "group": "irrigation"
  },
  {
    "slug": "mesures",
    "title": "Historique des mesures",
    "label": "Historique des mesures",
    "description": "Consultez, analysez et exportez les données enregistrées sur une période donnée",
    "group": "capteurs"
  },
  {
    "slug": "historique-meteo",
    "title": "Historique météo",
    "label": "Historique météo",
    "description": "Consultez et analysez les données météorologiques historiques de vos parcelles",
    "group": "meteo"
  },
  {
    "slug": "ferme",
    "title": "Ferme Al Atlas",
    "label": "Ferme Al Atlas",
    "description": "Région de Meknès　 ·　 Créée le 12 mars 2024",
    "group": "fermes"
  },
  {
    "slug": "exploitations",
    "title": "Mes exploitations",
    "label": "Mes exploitations",
    "description": "Consultez, gérez et localisez vos exploitations",
    "group": "fermes"
  },
  {
    "slug": "planification",
    "title": "Planification des irrigations",
    "label": "Planification des irrigations",
    "description": "Organisez, suivez et ajustez vos opérations d’irrigation",
    "group": "irrigation"
  },
  {
    "slug": "interventions",
    "title": "Suivi des interventions",
    "label": "Suivi des interventions",
    "description": "Gestion des traitements, irrigations, fertilisations et autres interventions",
    "group": "fermes"
  },
  {
    "slug": "supervision",
    "title": "Supervision des mesures",
    "label": "Supervision des mesures",
    "description": "Suivez les données de vos parcelles en temps réel simulé",
    "group": "capteurs"
  },
  {
    "slug": "recalcul",
    "title": "Recommandation d’irrigation",
    "label": "Recalcul intelligent",
    "description": "Estimez les besoins en eau, obtenez une planification et un recalcul automatique",
    "group": "irrigation"
  },
  {
    "slug": "irrigation",
    "title": "Recommandation d’irrigation",
    "label": "Recommandation d’irrigation",
    "description": "Estimez les besoins en eau de vos cultures à partir des données météo et d’humidité du sol",
    "group": "irrigation"
  },
  {
    "slug": "simulation",
    "title": "Supervision des mesures",
    "label": "Supervision simulée",
    "description": "Suivez les mesures actuelles de vos parcelles",
    "group": "capteurs"
  },
  {
    "slug": "tableau-de-bord",
    "title": "Tableau de bord",
    "label": "Tableau de bord",
    "description": "Vue d’ensemble de votre exploitation",
    "group": "dashboard"
  },
  {
    "slug": "previsions-irrigation",
    "title": "Recommandation d’irrigation",
    "label": "Prévisions des besoins",
    "description": "Estimation, recalcul automatique et planification pour une gestion optimale de l’eau",
    "group": "irrigation"
  },
  {
    "slug": "alertes",
    "title": "Alertes climatiques",
    "label": "Alertes climatiques",
    "description": "Surveillez les risques météorologiques et anticipez leur impact sur vos cultures",
    "group": "meteo"
  },
  {
    "slug": "capteurs",
    "title": "Données en temps réel",
    "label": "Données en temps réel",
    "description": "Visualisez les mesures de vos parcelles et l’état de vos capteurs",
    "group": "capteurs"
  },
  {
    "slug": "evolution-meteo",
    "title": "Météo et prévisions",
    "label": "Évolution des prévisions",
    "description": "Consultez la météo actuelle et l’évolution des conditions météorologiques",
    "group": "meteo"
  },
  {
    "slug": "sources",
    "title": "Sources de données",
    "label": "Sources de données",
    "description": "Gérez les sources, la collecte et la qualité des données utilisées par les modèles IA",
    "group": "capteurs"
  },
  {
    "slug": "meteo",
    "title": "Météo et prévisions",
    "label": "Météo et prévisions",
    "description": "Consultez les conditions actuelles, les prévisions et les risques climatiques pour vos parcelles",
    "group": "meteo"
  }
];

export const sections = [
  {
    "id": "dashboard",
    "title": "Tableau de bord",
    "icon": "House",
    "slugs": [
      "tableau-de-bord"
    ]
  },
  {
    "id": "fermes",
    "title": "Exploitations & Parcelles",
    "icon": "Sprout",
    "slugs": [
      "exploitations",
      "ferme",
      "parcelles",
      "parcelle",
      "parcelle-saine",
      "cultures",
      "interventions"
    ]
  },
  {
    "id": "capteurs",
    "title": "Capteurs & Données",
    "icon": "Radio",
    "slugs": [
      "capteurs",
      "supervision",
      "simulation",
      "mesures",
      "sources"
    ]
  },
  {
    "id": "diagnostic",
    "title": "Diagnostic des maladies",
    "icon": "Leaf",
    "slugs": [
      "diagnostic",
      "diagnostics"
    ]
  },
  {
    "id": "irrigation",
    "title": "Irrigation intelligente",
    "icon": "Droplet",
    "slugs": [
      "irrigation",
      "recalcul",
      "previsions-irrigation",
      "planification",
      "irrigations"
    ]
  },
  {
    "id": "meteo",
    "title": "Météo & Prévisions",
    "icon": "CloudSun",
    "slugs": [
      "meteo",
      "evolution-meteo",
      "alertes",
      "historique-meteo"
    ]
  }
];
export function findPage(slug: string): Page | undefined {
  return pages.find(page => page.slug === slug);
}
