import { Type } from '@angular/core';

export const loadPage: Record<string, () => Promise<Type<unknown>>> = {
  'parcelles': () => import('./parcelles/parcelles.component').then(m => m.ParcellesComponent),
  'parcelle-saine': () => import('./pages/parcelle-saine/parcelle-saine.component').then(m => m.ParcelleSaineComponent),
  'parcelle': () => import('./pages/parcelle/parcelle.component').then(m => m.ParcelleComponent),
  'diagnostic': () => import('./pages/diagnostic/diagnostic.component').then(m => m.DiagnosticComponent),
  'cultures': () => import('./pages/cultures/cultures.component').then(m => m.CulturesComponent),
  'diagnostics': () => import('./pages/diagnostics/diagnostics.component').then(m => m.DiagnosticsComponent),
  'irrigations': () => import('./pages/irrigations/irrigations.component').then(m => m.IrrigationsComponent),
  'mesures': () => import('./pages/mesures/mesures.component').then(m => m.MesuresComponent),
  'historique-meteo': () => import('./pages/historique-meteo/historique-meteo.component').then(m => m.HistoriqueMeteoComponent),
  'ferme': () => import('./pages/ferme/ferme.component').then(m => m.FermeComponent),
  'exploitations': () => import('./pages/exploitations/exploitations.component').then(m => m.ExploitationsComponent),
  'planification': () => import('./pages/planification/planification.component').then(m => m.PlanificationComponent),
  'interventions': () => import('./pages/interventions/interventions.component').then(m => m.InterventionsComponent),
  'supervision': () => import('./pages/supervision/supervision.component').then(m => m.SupervisionComponent),
  'recalcul': () => import('./pages/recalcul/recalcul.component').then(m => m.RecalculComponent),
  'irrigation': () => import('./pages/irrigation/irrigation.component').then(m => m.IrrigationComponent),
  'simulation': () => import('./pages/simulation/simulation.component').then(m => m.SimulationComponent),
  'tableau-de-bord': () => import('./pages/tableau-de-bord/tableau-de-bord.component').then(m => m.TableauDeBordComponent),
  'previsions-irrigation': () => import('./pages/previsions-irrigation/previsions-irrigation.component').then(m => m.PrevisionsIrrigationComponent),
  'alertes': () => import('./pages/alertes/alertes.component').then(m => m.AlertesComponent),
  'capteurs': () => import('./pages/capteurs/capteurs.component').then(m => m.CapteursComponent),
  'evolution-meteo': () => import('./pages/evolution-meteo/evolution-meteo.component').then(m => m.EvolutionMeteoComponent),
  'sources': () => import('./pages/sources/sources.component').then(m => m.SourcesComponent),
  'meteo': () => import('./pages/meteo/meteo.component').then(m => m.MeteoComponent)
};
