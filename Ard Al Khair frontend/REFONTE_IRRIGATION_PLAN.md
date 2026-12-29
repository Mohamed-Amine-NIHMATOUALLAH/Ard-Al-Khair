# PLAN DE REFONTE - MODULE IRRIGATION ARD AL KHAIR

## État actuel analysé
- Fichier HTML : 451 lignes
- 5 vues distinctes : recommendation, forecast, planning, recalculation, history
- Mode démonstration / mode connecté
- Structure actuelle : cartes empilées verticalement avec beaucoup d'espaces vides

## Problèmes identifiés
1. **Typographie trop petite** : textes de 12-14px, valeurs KPI de 18-20px
2. **Espaces mal utilisés** : cartes géantes avec peu de contenu
3. **KPI empilés verticalement** au lieu d'horizontalement
4. **Symboles décoratifs excessifs** : ◆, ▤, ⌁, etc.
5. **Messages répétitifs** de démonstration
6. **Graphiques trop petits**
7. **Tableaux compressés**
8. **Hiérarchie visuelle faible**

## Solution : Nouvelle architecture par page

### PAGE 1 : ANALYSE DE PARCELLE (recommendation)

**Structure cible :**
```
┌─────────────────────────────────────────────────────────────┐
│ EN-TÊTE                                                      │
│ Titre: Analyse de parcelle | Actions: [Actualiser]          │
│ Sélecteur parcelle                                           │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│ INFORMATIONS AGRONOMIQUES (1 card, format grille 2 col)     │
│ Culture · Stade · Surface · Sol · Kc · Profondeur racines   │
└─────────────────────────────────────────────────────────────┘

┌──────────┬──────────┬──────────┬──────────┐
│ KPI 1    │ KPI 2    │ KPI 3    │ KPI 4    │ ← Grille 4 colonnes
│ Besoin   │ ET0      │ ETc      │ Volume   │
│ 45 mm    │ 4.2 mm/j │ 5.1 mm/j │ 225 m³   │ ← Valeurs 32-40px
└──────────┴──────────┴──────────┴──────────┘

┌─────────────────────────────────────────────────────────────┐
│ GRAPHIQUE DES BESOINS (height: 400px minimum)               │
│ Courbe ETc + Besoin net                                      │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│ RECOMMANDATIONS D'IRRIGATION                                │
│ • Dose nette, dose brute, durée estimée                      │
│ • Explication courte et claire                               │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│ TABLEAU DÉTAILLÉ (optionnel, repliable)                     │
└─────────────────────────────────────────────────────────────┘
```

**Classes CSS à utiliser :**
- `.page-header`, `.page-title`, `.page-actions`
- `.content-card`, `.form-grid`, `.form-group`
- `.kpi-grid`, `.kpi-card`, `.kpi-value`, `.kpi-label`
- `.chart-container`, `.chart-wrapper`
- `.data-table`, `.table-wrapper`

### PAGE 2 : RECALCUL INTELLIGENT (recalculation)

**Structure cible :**
```
┌─────────────────────────────────────────────────────────────┐
│ EN-TÊTE : Recalcul intelligent                               │
│ Parcelle sélectionnée + Contrôle Kc                         │
└─────────────────────────────────────────────────────────────┘

┌──────────────────────┬──────────────────────┐
│ AVANT MODIFICATION   │ APRÈS MODIFICATION   │ ← 2 colonnes
│ Kc: 1.1              │ Kc: 1.3 (+18%)       │
│ Besoin: 45 mm        │ Besoin: 53 mm        │
│ Volume: 225 m³       │ Volume: 265 m³       │
└──────────────────────┴──────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│ GRAPHIQUE COMPARATIF                                        │
└─────────────────────────────────────────────────────────────┘

┌──────────┬──────────┬──────────┐
│ Écart    │ Variation│ Impact   │
│ +8 mm    │ +18%     │ Modéré   │
└──────────┴──────────┴──────────┘
```

### PAGE 3 : PRÉVISIONS (forecast)

**Structure cible :**
```
┌─────────────────────────────────────────────────────────────┐
│ EN-TÊTE : Prévisions des besoins en irrigation              │
│ Parcelle · Période : 7 jours                                │
└─────────────────────────────────────────────────────────────┘

┌──────────┬──────────┬──────────┬──────────┬──────────┬──────────┐
│ Besoin   │ Besoin/j │ ET0 moy  │ ETc moy  │ Pluie    │ Volume   │
│ total    │          │          │          │ efficace │ brut     │
│ 52 mm    │ 7.4 mm   │ 4.5 mm/j │ 5.5 mm/j │ 2 mm     │ 260 m³   │
└──────────┴──────────┴──────────┴──────────┴──────────┴──────────┘

┌─────────────────────────────────────────────────────────────┐
│ GRAPHIQUE PRINCIPAL (height: 450px)                         │
│ Évolution ETc, Besoin net, Pluie sur 7 jours                │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│ TABLEAU DÉTAILLÉ PAR JOUR                                   │
│ Date | ET0 | Kc | ETc | Pluie | Besoin net | Volume brut   │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│ BILAN ET HYPOTHÈSES (section repliable)                     │
└─────────────────────────────────────────────────────────────┘
```

### PAGE 4 : PLANIFICATION (planning)

**Structure cible :**
```
┌─────────────────────────────────────────────────────────────┐
│ EN-TÊTE : Planification des irrigations                      │
└─────────────────────────────────────────────────────────────┘

┌──────────┬──────────┬──────────┬──────────┬──────────┐
│ Planif.  │ Terminées│ Reportées│ Volume   │ Prochaine│
│ 8        │ 12       │ 2        │ 3200 m³  │ 25 déc   │
└──────────┴──────────┴──────────┴──────────┴──────────┘

┌────────────────────────────┬────────────────────────────┐
│ CALENDRIER                 │ ACTIONS RAPIDES            │
│ Vue mois/semaine           │ + Nouvelle opération       │
│                            │ Liste prochaines op.       │
└────────────────────────────┴────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│ LISTE DES OPÉRATIONS                                        │
│ Tableau avec actions : Modifier · Reporter · Terminer       │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│ FORMULAIRE (modal ou section)                               │
│ Parcelle · Date · Heure · Volume · Durée · Notes            │
└─────────────────────────────────────────────────────────────┘
```

### PAGE 5 : HISTORIQUE (history)

**Structure cible :**
```
┌─────────────────────────────────────────────────────────────┐
│ EN-TÊTE : Historique des irrigations                         │
└─────────────────────────────────────────────────────────────┘

┌──────────┬──────────┬──────────┬──────────┐
│ Opérat.  │ Volume   │ Volume   │ Annulées │ ← Ligne horizontale
│ terminées│ estimé   │ réel     │          │
│ 24       │ 5400 m³  │ 5680 m³  │ 3        │
└──────────┴──────────┴──────────┴──────────┘

┌────────────────────────────┬────────────────────────────┐
│ GRAPHIQUE 1                │ GRAPHIQUE 2                │
│ Évolution mensuelle        │ Répartition par parcelle   │
└────────────────────────────┴────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│ FILTRES                                                     │
│ Parcelle · Statut · Date début · Date fin                   │
└─────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────┐
│ TABLEAU HISTORIQUE                                          │
│ Date | Parcelle | Culture | Vol. estimé | Vol. réel | Stat.│
└─────────────────────────────────────────────────────────────┘
```

## Modifications TypeScript nécessaires

### Dans irrigation-live.component.ts

1. **Supprimer les computed() inutiles pour les symboles décoratifs**
2. **Ajouter des helpers pour formater les grandes valeurs**
3. **Simplifier les labels**

```typescript
// Helpers de formatage
formatLargeNumber(value: number): string {
  return value >= 1000 ? `${(value / 1000).toFixed(1)}k` : value.toFixed(0);
}

formatPercentage(value: number): string {
  return `${value > 0 ? '+' : ''}${value.toFixed(1)}%`;
}

// Labels simplifiés
getPageTitle(view: string): string {
  const titles = {
    recommendation: 'Analyse de parcelle',
    forecast: 'Prévisions des besoins en irrigation',
    planning: 'Planification des irrigations',
    recalculation: 'Recalcul intelligent',
    history: 'Historique des irrigations'
  };
  return titles[view] || 'Irrigation intelligente';
}
```

## Classes CSS à supprimer

- `.section-icon` (symboles décoratifs)
- `.section-kicker` (labels en majuscules partout)
- `.demo-banner` (déjà supprimé)
- `.terrain-scene` (animation terrain 3D inutile dans header)
- Toutes les classes avec `demo-` prefix si mode démo désactivé

## Classes CSS à conserver mais modifier

- `.irrigation-header` → Simplifier, réduire hauteur
- `.card` → Renommer `.content-card` pour clarté
- `.result-metrics` → Remplacer par `.kpi-grid`
- `.kpi-card` → Recréer complètement avec nouvelles dimensions

## Ordre d'implémentation

1. ✅ **CSS moderne créé** - Nouveau système de design
2. ⏳ **Refonte PAGE 1 (recommendation)** - Modèle de référence
3. ⏳ **Refonte PAGE 2 (recalculation)** - Comparaison
4. ⏳ **Refonte PAGE 3 (forecast)** - Prévisions
5. ⏳ **Refonte PAGE 4 (planning)** - Planification
6. ⏳ **Refonte PAGE 5 (history)** - Historique
7. ⏳ **Mode démonstration** - Indicateur discret unique
8. ⏳ **Tests responsive** - Desktop, tablette, mobile
9. ⏳ **Build production** - Vérification finale

## Fichiers à modifier

- `irrigation-live.component.html` (451 lignes → ~350 lignes optimisées)
- `irrigation-live.component.scss` (✅ FAIT)
- `irrigation-live.component.ts` (ajout helpers, simplification)
- `irrigation-records.component.html` (planning/history sous-composant)
- `irrigation-demo.service.ts` (nettoyage messages)

## Validation finale

- [ ] KPI en grille horizontale sur toutes les pages
- [ ] Valeurs 32-40px minimum
- [ ] Texte principal 15-16px
- [ ] Graphiques height 400px minimum
- [ ] Tableaux lisibles sans zoom
- [ ] Pas de symboles décoratifs
- [ ] Labels explicites
- [ ] Responsive mobile correct
- [ ] Build production réussi
- [ ] Navigation fonctionnelle
- [ ] Données cohérentes entre pages
