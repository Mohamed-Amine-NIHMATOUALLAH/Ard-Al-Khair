import { Injectable } from '@angular/core';

@Injectable({providedIn:'root'})
export class DashboardDemo {
  readonly forecasts = [
    ['Aujourd’hui','sun','26° / 14°'],['Demain','cloud','24° / 13°'],['Mer.','sun','27° / 15°']
  ];
  readonly models = [
    ['Diagnostic des maladies','Maladie détectée : Tache foliaire','Confiance :','93 %','leaf-photo','diagnostic'],
    ['Irrigation intelligente','Besoin estimé :','Recommandation : Irriguer dans 2 jours','18 mm','water-model','irrigation'],
    ['Prévisions et risques','Risque de chaleur : Modéré','Confiance :','87 %','cloud-model','alertes']
  ];
  readonly jobs = [
    ['Diagnostic de maladie effectué','Parcelle P-03 – Tache foliaire (93 %)','Réalisée','Aujourd’hui à 10:24','diagnostics'],
    ['Recommandation d’irrigation générée','Parcelle P-01 – Irriguer dans 2 jours','Planifiée','Aujourd’hui à 08:17','planification'],
    ['Données de capteurs mises à jour','Parcelle P-02 – Humidité du sol : 22 %','En attente','Hier à 18:40','mesures']
  ];
  readonly temperature='25 °C';
  readonly weather=[['humidity','45 %'],['wind','12 km/h'],['rain','0 mm']];
  readonly values=[35,27.5,25.5,31,32.5,27.7,26.7];
}
