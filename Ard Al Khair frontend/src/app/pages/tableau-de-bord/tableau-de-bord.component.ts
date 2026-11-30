import { Component, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  standalone: true,
  imports: [RouterLink],
  templateUrl: './tableau-de-bord.component.html',
  styleUrl: './tableau-de-bord.component.scss'
})
export class TableauDeBordComponent {
  readonly art = 'assets/images/dashboard/';
  readonly kpis = [
    {label:'Exploitations', value:'5', icon:'farm', growth:'+0%', route:'exploitations'},
    {label:'Parcelles', value:'24', icon:'field', growth:'+8% ↑', route:'parcelles'},
    {label:'Cultures', value:'8', icon:'plant', growth:'+12% ↑', route:'cultures'},
    {label:'Surface totale', value:'342.5 ha', icon:'area', growth:'', route:'parcelles'}
  ];
  readonly states = ['Saines : 67 % (16)', 'À surveiller : 21 % (5)', 'À risque : 12 % (3)'];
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
  readonly days = signal(7);
  readonly info = signal(false);
  readonly active = signal<number | null>(null);
  readonly values = [35,27.5,25.5,31,32.5,27.7,26.7];
  get series() {
    const offset = 7-this.days();
    return this.values.slice(offset).map((value,i)=>({
      x:60+i*410/(this.days()-1), y:141-(value-20)*6.2, value, day:10+i+offset
    }));
  }
  get points() {return this.series.map(p=>p.x+','+p.y).join(' ');}
  period(value:string) { this.days.set(Number(value)); this.active.set(null); }
}
