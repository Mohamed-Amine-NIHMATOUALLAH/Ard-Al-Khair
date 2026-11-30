# Validation de la phase 3

Les 24 composants Angular dédiés ont été compilés en production et ouverts dans Edge. Chaque page dispose de son original, de sa capture, d’une comparaison côte à côte, d’une superposition, d’une carte des écarts et d’un relevé de métriques dans `validation/phase-3/`.

Le SSIM moyen passe de 0.6460 en phase 2 à 0.6463 en phase 3. La MAE normalisée moyenne passe de 0.0997 à 0.0979. 9 écrans progressent en SSIM et 11 en MAE. 0 écran(s) atteignent le SSIM cible de 0,98. L’examen visuel montre des écarts de contenu et de disposition.

## Protocole

Edge avec viewport aux dimensions natives de chaque PNG, facteur de densité 1 et zoom initial 100 %. Navigation directe, défilement à zéro, polices locales prêtes, images décodées et animations désactivées avant capture. Les données et les contrôles sont ceux de l’état initial de démonstration. Certaines valeurs et sélections diffèrent de la référence. Les métriques englobent toute l’image affichée, y compris les textes, la navigation et les arrière-plans.

Le SSIM est calculé sur la luminance 8 bits avec la fonction structural_similarity de scikit-image, une fenêtre gaussienne de sigma 1,5, une dynamique de 255 et la covariance de population. La MAE est la moyenne de la différence absolue de tous les canaux RVB divisée par 255. Les trois phases utilisent ce même protocole. Les captures historiques présentant un écart de largeur ou hauteur sont redimensionnées en Lanczos aux dimensions natives. Les captures de phase 3 sont comparées à leur résolution exacte. La superposition mélange les deux images à parts égales. La carte des différences multiplie l’écart absolu de chaque canal par trois pour le rendre visible.

Les valeurs X, Y, largeur, hauteur, padding, marges, couleur et police calculées pour les éléments Angular sont dans metrics.json. L’audit des assets localise les 30 extractions par comparaison exacte des pixels source. Les propriétés CSS originales et la police exacte ne peuvent être attribuées avec certitude à partir des PNG seuls.

## Bilan individuel

| Nº | Template et route | Correction principale | Test | SSIM phase 3 | MAE phase 3 | Écart restant |
|---:|---|---|---|---:|---:|---|
| 1 | Cartographie des parcelles agricoles.png · /parcelles | Resserrement de la fiche latérale et largeur des commandes carte/liste. Édition locale du contour P-02 avec sommets accessibles au clavier, annulation, menu secondaire et commande plein écran. | Sélection de filtre | 0.6357 | 0.0862 | La carte satellite contient encore des repères raster. Les limites modifiées sont conservées dans la vue de démonstration ouverte. |
| 2 | Détail de la parcelle P-02 saine.png · /parcelle-saine | Cadrage de la photo d’olivier et hauteur du graphique du sol. | Ouverture ou activation de la première action | 0.6480 | 0.0911 | La typographie des métadonnées, les statuts des indicateurs et le détail des recommandations diffèrent. |
| 3 | Détail de la parcelle P-02.png · /parcelle | Hauteur des lignes de sol et proportion de la photo de la culture. | Bascule d’onglet | 0.6388 | 0.1020 | Les actions secondaires, les pictogrammes de sol et certains interlignes diffèrent. |
| 4 | Diagnostic agricole par intelligence artificielle.png · /diagnostic | Zone de dépôt, alignement du bouton d’analyse, carte de confiance et dates de l’historique. Filtres replacés dans le panneau d’import. La colonne Image précède le résultat dans l’historique. | Sélection de filtre | 0.6695 | 0.0876 | Le détail IA, les actions de suppression de photo et les boutons de l’historique diffèrent de la référence. |
| 5 | Gestion des cultures – Tableau de suivi agricole.png · /cultures | Couleurs des compteurs, hauteur des entrées et calendrier cultural. | Sélection de filtre | 0.6809 | 0.0867 | Les barres du calendrier cultural et les commandes par ligne restent différentes. |
| 6 | Historique des diagnostics agricoles IA.png · /diagnostics | Pagination fonctionnelle et proportions du panneau de résultat et de la miniature. Vérification de la pagination sur cinq lignes par page, aller et retour, et surbrillance de la confiance. | Sélection de filtre | 0.6540 | 0.1002 | Le tri, les pictogrammes, les couleurs de confiance et le détail des recommandations présentent des écarts. |
| 7 | Historique des irrigations intelligentes.png · /irrigations | Pagination, interlignage du journal et hauteur de la photographie de tomates. | Sélection de filtre | 0.6415 | 0.1026 | Le tableau contient moins de données que le journal de référence. Les badges IA, la durée et certaines actions sont incomplets. |
| 8 | Historique des mesures agricoles.png · /mesures | Hauteur du graphique historique et en-têtes du tableau de mesures. Deux séries indépendantes avec échelles humidité et température. Exports déplacés dans la carte prévue. Contrôle de la période personnalisée et du résultat vide. | Sélection de filtre | 0.6521 | 0.0895 | Les deux axes sont reproduits. Les courbes restent linéaires entre points, et les puces de source et le bloc qualité diffèrent. |
| 9 | Historique météo des parcelles agricoles.png · /historique-meteo | Pagination de l’historique météo et hauteur de la courbe. Séries minimale et maximale distinctes, domaine de température et dates de la référence. | Sélection de filtre | 0.6676 | 0.0889 | Sélection rapide des variables et densité du tableau différentes. Courbes tracées à partir des points lus sur la référence. |
| 10 | Interface épurée de la Ferme Al Atlas.png · /ferme | Répartition des cultures distincte du graphique de santé et carte de l’exploitation. | Bascule d’onglet | 0.5822 | 0.1262 | La répartition des cultures et les informations par parcelle ne coïncident pas entièrement. |
| 11 | Mes exploitations agricoles cartographiées.png · /exploitations | Hiérarchie des fiches et disposition de l’action dans les modes cartes et liste. | Bascule d’onglet | 0.6626 | 0.0784 | Les quatre exploitations secondaires ne disposent pas du même détail que Ferme Al Atlas. Les titres de bannière sont raster. |
| 12 | Planification intelligente des irrigations.png · /planification | Cellules du calendrier, champs du formulaire et bouton de planification. Légende des cinq états du calendrier et signalisation des jours programmés. | Bascule d’onglet | 0.6163 | 0.1192 | Les contrôles de proposition IA, les marqueurs et le formulaire comportent moins de détails que le PNG. |
| 13 | Suivi des interventions agricoles.png · /interventions | Marqueurs et dates de la chronologie et densité du tableau. | Bascule d’onglet | 0.6440 | 0.0935 | Actions secondaires du panneau de détail et chronologie encore différentes. |
| 14 | Supervision des mesures agricoles en temps réel-2.png · /supervision | État de simulation, carte d’humidité, taille du graphique et cartes de mesure. Sélection individuelle des séries de mesures et marqueurs avec valeurs au survol. | Sélection de filtre | 0.6859 | 0.0828 | Les valeurs des séries secondaires sont simulées. Les badges des sources et le graphique diffèrent. |
| 15 | Tableau d’irrigation intelligente ARD AL KHAIR (1).png · /recalcul | Contrôles radio du recalcul et hiérarchie de la recommandation. Valeurs quotidiennes du sol et seuil à 20 %. Changement de variable avec les onglets. | Bascule d’onglet | 0.6038 | 0.1080 | La zone de prévision, le trait pointillé et l’information météo restent différents. |
| 16 | Tableau d’irrigation intelligente ARD AL KHAIR.png · /irrigation | Commandes d’irrigation en pile et séparation des estimations. Séries d’humidité, d’évapotranspiration et de précipitations selon l’onglet sélectionné. | Bascule d’onglet | 0.6611 | 0.0928 | Disposition des onglets du graphique et comparaison des scénarios différentes. |
| 17 | Tableau de bord ARD AL KHAIR en temps réel simulé-1.png · /simulation | Badge de supervision simulée, hauteur du graphique et espacement des sources. Choix des séries, échelle et légendes de la supervision simulée. | Sélection de filtre | 0.6797 | 0.0864 | Les sources et le statut de synchronisation restent simulés. Les valeurs et badges du tableau diffèrent. |
| 18 | Tableau de bord ARD AL KHAIR.png · /tableau-de-bord | Valeurs de la série d’humidité et présentation de la météo à trois jours. Sept points quotidiens de 10 à 16 novembre sur une échelle de 20 à 40 %. | Navigation depuis la fiche | 0.5488 | 0.1132 | Les KPI, la météo compacte et le suivi des interventions présentent des écarts de contenu et de position. |
| 19 | Tableau de bord d’irrigation intelligente.png · /previsions-irrigation | Prévision d’irrigation en millimètres et carte des paramètres de recalcul. Prévisions en millimètres et série des besoins en eau. | Bascule d’onglet | 0.6179 | 0.1147 | Les cartes de besoin en eau et le recalcul restent simulés. Les estimations et les boutons diffèrent. |
| 20 | Tableau de bord des alertes climatiques agricoles.png · /alertes | Carte de risque, espacement des alertes et panneau de détail. | Sélection de filtre | 0.6757 | 0.1050 | Le détail de l’alerte, les badges de gravité et la carte présentent des écarts. |
| 21 | Tableau de bord des capteurs agricoles.png · /capteurs | Ratio de la carte du capteur, conductivité et hauteur du graphe de supervision. Courbes sélectionnables, y compris la conductivité. | Sélection de filtre | 0.6318 | 0.1177 | Les graduations des séries secondaires et les détails de batterie et signal diffèrent. |
| 22 | Tableau de bord météo agricole vert et blanc.png · /evolution-meteo | Couleurs des conditions actuelles et bandeau d’alerte sur la grille météo. Minimales et maximales indépendantes, affichage des précipitations via l’onglet. | Bascule d’onglet | 0.6700 | 0.0945 | Différences sur les cartes journalières, le détail de prévision et la position du bandeau de risque. |
| 23 | Tableau des sources de données agricoles.png · /sources | Badges des sources du catalogue et espacement des cellules. | Ouverture ou activation de la première action | 0.6866 | 0.0827 | Pictogrammes des fiches, badges d’utilisation, période et édition du catalogue différents. |
| 24 | Tableau météo agricole d’Ard Al Khair.png · /meteo | Hauteur des conditions, des indicateurs d’irrigation et des prévisions, fond de l’alerte. | Sélection de filtre | 0.6577 | 0.1008 | Les cartes journalières, l’impact agricole et le bandeau de risque présentent des écarts. |

## Tests

Production réussie. Les 24 routes ont été contrôlées sans image manquante ni erreur console détectée. Les contrôles complémentaires couvrent la sélection de séries, la pagination, les bornes de date et les sommets de parcelle.

- Carte, liste, sélection P-02 et route de détail
- Onglet de culture
- Filtre Culture sur historique des diagnostics
- Export CSV
- Import et aperçu de photo
- Diagnostic simulé signalé
- Planification ajoutée au tableau
- Recherche et navigation Angular
- Largeur 390 px sans débordement global sur cinq vues
