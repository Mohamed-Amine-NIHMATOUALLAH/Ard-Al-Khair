# Validation visuelle — Phase 2

Compilation de production réussie. Les 24 routes ont été capturées dans Edge à la largeur et à la hauteur du PNG correspondant. Pour chaque route, les ressources image ont été décodées et les erreurs JavaScript, console et HTTP surveillées. Les tests ont également contrôlé le menu actif et une interaction.

## Écarts par ordre de priorité

La priorité 1 concerne la composition ou le contenu visible. La priorité 2 regroupe les différences de finition qui persistent après la correction. Les vues restent des reproductions partielles. Les données et résultats IA relèvent de la démonstration.

| Template | Route | Priorité 1 au départ | Corrections apportées | Écarts restants | Test réussi | Contrôle visuel | Écart avant → après |
|---|---|---|---|---|---|---|---:|
| Cartographie des parcelles agricoles.png | /parcelles | Carte trop haute dans la page et choix des parcelles sous l’image | Composant dédié, filtres sur une ligne, sélection directement sur la carte et fiche latérale | Les repères et le fond satellite restent raster. L’action secondaire ouvre la fiche saine. | Sélection de filtre | Comparée, écarts visibles | 29.56 → 14.35 |
| Détail de la parcelle P-02 saine.png | /parcelle-saine | Fiche trop longue et statut de santé peu visible | Fiche ramenée à sept lignes, badge Saine, quatre indicateurs et deux panneaux inférieurs | Courbe de démonstration et détails des recommandations. | Ouverture ou activation de la première action | Comparée, écarts visibles | 26.48 → 18.26 |
| Détail de la parcelle P-02.png | /parcelle | Largeurs des deux colonnes et métadonnées du titre | Colonnes carte/sol ajustées, surface 20 ha et badge alignés sur la fiche | Pictogrammes, hauteurs de ligne et densité de la fiche culture. | Bascule d’onglet | Comparée, écarts visibles | 31.97 → 22.20 |
| Diagnostic agricole par intelligence artificielle.png | /diagnostic | Résultat diagnostique peu hiérarchisé | Panneau maladie, confiance, aperçu, recommandations et historique pleine largeur | Les filtres restent au-dessus des panneaux et le traitement de l’image est simulé. | Sélection de filtre | Comparée, écarts visibles | 26.68 → 25.58 |
| Gestion des cultures – Tableau de suivi agricole.png | /cultures | Grille mensuelle à la place des périodes culturales | Calendrier sur douze mois avec trois lignes colorées, compteurs et liste en pleine largeur | Longueur des phases et actions par ligne. | Sélection de filtre | Comparée, écarts visibles | 18.76 → 16.72 |
| Historique des diagnostics agricoles IA.png | /diagnostics | Disposition des miniatures et détail trop compact | Colonnes rééquilibrées, photos agrandies, panneau de confiance et recommandations | Ordre des colonnes, badges et pagination. | Sélection de filtre | Comparée, écarts visibles | 25.25 → 22.89 |
| Historique des irrigations intelligentes.png | /irrigations | Comparaison IA placée sous le tableau | Comparaison alignée sous la fiche à droite, liste sur deux rangées à gauche | Pagination et colonnes secondaires du journal. | Sélection de filtre | Comparée, écarts visibles | 22.40 → 21.40 |
| Historique des mesures agricoles.png | /mesures | Courbes, dates et panneau export disposés différemment | Qualité et export à droite, dates historiques et marqueurs sur le graphique | Le deuxième axe, la courbe de température et les commandes d’export diffèrent. | Sélection de filtre | Comparée, écarts visibles | 17.32 → 17.05 |
| Historique météo des parcelles agricoles.png | /historique-meteo | Échelle du graphique et position du résumé | Dates historiques et graduations en degrés, résumé et variables à droite | La sélection rapide, les séries météo et le tableau restent partiels. | Sélection de filtre | Comparée, écarts visibles | 19.04 → 17.75 |
| Interface épurée de la Ferme Al Atlas.png | /ferme | Fiches de synthèse dispersées | Carte et liste côte à côte, quatre synthèses en dessous, légende des cultures corrigée | Couleurs et proportions des secteurs de culture. | Bascule d’onglet | Comparée, écarts visibles | 27.08 → 25.52 |
| Mes exploitations agricoles cartographiées.png | /exploitations | Grille des exploitations décalée verticalement | Bannière, sélecteur Carte/Liste et action regroupés sur le rang du titre, cinq fiches sur deux rangées | Détails et actions des quatre exploitations secondaires. | Bascule d’onglet | Comparée, écarts visibles | 39.35 → 12.78 |
| Planification intelligente des irrigations.png | /planification | Calendrier sans légende et commandes trop éloignées | Calendrier et programmation à gauche, proposition et formulaire à droite, commandes rapprochées | Marqueurs détaillés des jours et actions sur la proposition IA. | Bascule d’onglet | Comparée, écarts visibles | 24.84 → 23.81 |
| Suivi des interventions agricoles.png | /interventions | Chronologie rendue comme une liste verticale | Frise horizontale sous la liste et fiche de détail à droite | Actions de modification et suppression dans le détail. | Bascule d’onglet | Comparée, écarts visibles | 19.82 → 18.03 |
| Supervision des mesures agricoles en temps réel-2.png | /supervision | Disposition des sources et défaut de signalement de la simulation | Indicateurs pleine largeur, sources à droite, badge Temps réel simulé | État des sources, unités et représentation des séries. | Sélection de filtre | Comparée, écarts visibles | 16.36 → 15.78 |
| Tableau d’irrigation intelligente ARD AL KHAIR (1).png | /recalcul | Recalcul réduit à une liste de propriétés | Encart de recommandation, estimations, activation et choix de fréquence du recalcul | Carte de prévision à court terme et recalcul métier simulé. | Bascule d’onglet | Comparée, écarts visibles | 25.00 → 23.23 |
| Tableau d’irrigation intelligente ARD AL KHAIR.png | /irrigation | Recommandation et actions peu hiérarchisées | Encart vert, trois estimations, conditions sous la courbe et actions à droite | Données, graduations et comparaison des scénarios. | Bascule d’onglet | Comparée, écarts visibles | 23.16 → 22.92 |
| Tableau de bord ARD AL KHAIR en temps réel simulé-1.png | /simulation | Source simulée peu identifiable | Badge de simulation, graphique et mesures à gauche, source à droite | Densité du tableau et représentation des séries. | Sélection de filtre | Comparée, écarts visibles | 17.15 → 16.47 |
| Tableau de bord ARD AL KHAIR.png | /tableau-de-bord | Répartition des panneaux et météo trop haute | Grille dédiée, température et prévisions sur trois jours, points de la courbe et compteurs | Graphique, badges d’évolution et chronologie du suivi. | Navigation depuis la fiche | Comparée, écarts visibles | 22.24 → 21.54 |
| Tableau de bord d’irrigation intelligente.png | /previsions-irrigation | Prévisions et recalcul placés sur une même rangée | Prévisions sous les conditions, proposition et recalcul dans la colonne droite | Les cartes journalières utilisent encore le composant de prévisions météo. | Bascule d’onglet | Comparée, écarts visibles | 21.42 → 21.31 |
| Tableau de bord des alertes climatiques agricoles.png | /alertes | Carte et détail de risque à des emplacements différents | Niveau et carte à gauche, tableau au centre, détail à droite | Sévérités, badges et détail des recommandations. | Sélection de filtre | Comparée, écarts visibles | 23.88 → 23.08 |
| Tableau de bord des capteurs agricoles.png | /capteurs | Carte du capteur et tableau de mesures des proportions différentes | KPI sur toute la ligne, courbe et fiche capteur, carte et tableau en dessous | Ratio de carte, contrôle des séries et détails du capteur. | Sélection de filtre | Comparée, écarts visibles | 24.62 → 23.87 |
| Tableau de bord météo agricole vert et blanc.png | /evolution-meteo | Graphique météo et détail journalier trop dispersés | Courbe à droite des conditions, commandes rapprochées, prévisions et détail en dessous | Les cartes et la hauteur du bandeau de risque diffèrent. | Bascule d’onglet | Comparée, écarts visibles | 21.23 → 19.44 |
| Tableau des sources de données agricoles.png | /sources | Trois sources condensées en compteurs | Trois fiches dédiées avec disponibilité, période, synchronisation, variables et qualité. Catalogue en dessous | Pictogrammes, badges par modèle et édition du catalogue. | Ouverture ou activation de la première action | Comparée, écarts visibles | 17.90 → 15.97 |
| Tableau météo agricole d’Ard Al Khair.png | /meteo | Cartes météo et indicateurs insuffisamment distincts | Trois colonnes, conditions actuelles, indicateurs d’irrigation, prévisions et impact | Densité des cartes et traitement visuel de l’alerte de pluie. | Sélection de filtre | Comparée, écarts visibles | 20.96 → 20.59 |

## Mesure et captures

Les colonnes numériques indiquent la différence absolue moyenne des canaux RVB, sur une échelle de 0 à 255, après réduction des images à 128 × 72 pixels. Une valeur plus faible indique des couleurs moyennes plus proches aux mêmes endroits. Cette mesure est peu sensible aux petits libellés et aux détails fins. Les captures PNG de la phase 1 ont servi de point de départ. Les comparatifs de phase 2 montrent la référence à gauche et Angular à droite.

## Parcours de régression

Les neuf scénarios suivants ont réussi.

- Carte, liste, sélection P-02 et route de détail
- Onglet de culture
- Filtre Culture sur historique des diagnostics
- Export CSV
- Import et aperçu de photo
- Diagnostic simulé signalé
- Planification ajoutée au tableau
- Recherche et navigation Angular
- Largeur 390 px sans débordement global sur cinq vues

## Portée

Les 24 routes ont un composant chargé à la demande. La cartographie possède son interface dédiée. Les autres composants composent leurs panneaux avec un cadre partagé. Les données, les contrôles et les cartes communes conservent les services de démonstration. Les modifications ont été compilées et vérifiées par séries successives, puis contrôlées dans la compilation finale. Les polices et certains détails des maquettes raster restent approximatifs.

## Reprise de la phase 3

Les 24 routes ont été comparées aux PNG originaux et les neuf scénarios de régression passent. Le SSIM moyen atteint 0,6463 et la MAE normalisée moyenne 0,0979. Les 24 pages restent sous la cible de 0,98. Le rapport individuel et les captures documentent les écarts à reprendre.

[Bilan des 24 pages](VALIDATION_PHASE_3.md) · [Comparaisons et progression](validation/phase-3/PROGRESS.md) · [Écarts restants](REMAINING_DIFFERENCES.md)
