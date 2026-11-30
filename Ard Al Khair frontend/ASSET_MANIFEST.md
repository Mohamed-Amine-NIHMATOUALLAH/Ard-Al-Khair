# Manifeste des assets

Les 25 PNG de `src/assets/images` sont des recadrages des maquettes fournies. Les cartes satellites conservent les repères, limites et légendes incrustés dans la référence.

| Page ou usage | Fichier | Maquette d’origine | Statut |
|---|---|---|---|
| Toutes les routes | logo.png | Cartographie des parcelles agricoles.png | Original, recadré |
| Toutes les routes | sidebar.png | Cartographie des parcelles agricoles.png | Original, recadré |
| /parcelles | carte-parcelles.png | Cartographie des parcelles agricoles.png | Original, recadré |
| /parcelle-saine | carte-saine.png | Détail de la parcelle P-02 saine.png | Original, recadré |
| /parcelle-saine | olives-saines.png | Détail de la parcelle P-02 saine.png | Original, recadré |
| /parcelle | carte-p02.png | Détail de la parcelle P-02.png | Original, recadré |
| /parcelle | olives.png | Détail de la parcelle P-02.png | Original, recadré |
| /diagnostic | tomate.png | Diagnostic agricole par intelligence artificielle.png | Original, recadré |
| /diagnostics | tomate-detail.png | Historique des diagnostics agricoles IA.png | Original, recadré |
| /irrigations | tomates.png | Historique des irrigations intelligentes.png | Original, recadré |
| /ferme | carte-ferme.png | Interface épurée de la Ferme Al Atlas.png | Original, recadré |
| /exploitations | banniere-exploitations.png | Mes exploitations agricoles cartographiées.png | Original, recadré |
| /exploitations | carte-atlas.png | Mes exploitations agricoles cartographiées.png | Original, recadré |
| /exploitations | carte-oued.png | Mes exploitations agricoles cartographiées.png | Original, recadré |
| /exploitations | carte-ghazala.png | Mes exploitations agricoles cartographiées.png | Original, recadré |
| /exploitations | carte-amal.png | Mes exploitations agricoles cartographiées.png | Original, recadré |
| /exploitations | carte-tafilalet.png | Mes exploitations agricoles cartographiées.png | Original, recadré |
| /tableau-de-bord | banniere-accueil.png | Tableau de bord ARD AL KHAIR.png | Original, recadré |
| /alertes | carte-alertes.png | Tableau de bord des alertes climatiques agricoles.png | Original, recadré |
| /capteurs | carte-capteur.png | Tableau de bord des capteurs agricoles.png | Original, recadré |
| /diagnostic | tomate-resultat.png | Diagnostic agricole par intelligence artificielle.png | Original, recadré |
| /diagnostic et /diagnostics | diagnostic-1.png | Diagnostic agricole par intelligence artificielle.png | Original, recadré |
| /diagnostic et /diagnostics | diagnostic-2.png | Diagnostic agricole par intelligence artificielle.png | Original, recadré |
| /diagnostic et /diagnostics | diagnostic-3.png | Diagnostic agricole par intelligence artificielle.png | Original, recadré |
| /tableau-de-bord | feuille-accueil.png | Tableau de bord ARD AL KHAIR.png | Original, recadré |

Les icônes sont recréées en SVG dans `src/app/icon.component.ts`. Les graphiques et les pictogrammes météo sont dessinés en SVG. La maquette ne fournit pas la police d’origine. Segoe UI, avec Arial comme police de secours, est utilisée dans l’application. Les bannières comprennent le texte intégré dans la maquette originale.

## Audit phase 3

Les coordonnées sont exprimées en pixels natifs depuis le coin supérieur gauche du PNG original. Chaque rectangle indiqué a été vérifié par comparaison exacte de ses pixels RVB.

| Asset | Référence | X, Y, largeur, hauteur | Usage |
|---|---|---|---|
| images/logo.png | Cartographie des parcelles agricoles.png | [33, 14, 225, 81] | Toutes les routes |
| images/sidebar.png | Cartographie des parcelles agricoles.png | [0, 818, 288, 123] | Toutes les routes |
| images/carte-parcelles.png | Cartographie des parcelles agricoles.png | [326, 314, 910, 550] | /parcelles |
| images/carte-saine.png | Détail de la parcelle P-02 saine.png | [326, 328, 648, 233] | /parcelle-saine |
| images/olives-saines.png | Détail de la parcelle P-02 saine.png | [1412, 331, 221, 222] | /parcelle-saine |
| images/carte-p02.png | Détail de la parcelle P-02.png | [330, 349, 698, 247] | /parcelle |
| images/olives.png | Détail de la parcelle P-02.png | [335, 688, 241, 196] | /parcelle |
| images/tomate.png | Diagnostic agricole par intelligence artificielle.png | [763, 383, 258, 185] | /diagnostic |
| images/tomate-detail.png | Historique des diagnostics agricoles IA.png | [1160, 385, 182, 263] | /diagnostics |
| images/tomates.png | Historique des irrigations intelligentes.png | [1475, 391, 167, 173] | /irrigations |
| images/carte-ferme.png | Interface épurée de la Ferme Al Atlas.png | [326, 349, 618, 289] | /ferme |
| images/banniere-exploitations.png | Mes exploitations agricoles cartographiées.png | [314, 87, 1340, 141] | /exploitations |
| images/carte-atlas.png | Mes exploitations agricoles cartographiées.png | [317, 373, 433, 104] | /exploitations |
| images/carte-oued.png | Mes exploitations agricoles cartographiées.png | [773, 373, 431, 104] | /exploitations |
| images/carte-ghazala.png | Mes exploitations agricoles cartographiées.png | [1227, 373, 428, 104] | /exploitations |
| images/carte-amal.png | Mes exploitations agricoles cartographiées.png | [317, 633, 432, 105] | /exploitations |
| images/carte-tafilalet.png | Mes exploitations agricoles cartographiées.png | [773, 633, 433, 105] | /exploitations |
| images/banniere-accueil.png | Tableau de bord ARD AL KHAIR.png | [309, 88, 1346, 144] | /tableau-de-bord |
| images/carte-alertes.png | Tableau de bord des alertes climatiques agricoles.png | [326, 617, 255, 194] | /alertes |
| images/carte-capteur.png | Tableau de bord des capteurs agricoles.png | [326, 751, 635, 173] | /capteurs |
| images/tomate-resultat.png | Diagnostic agricole par intelligence artificielle.png | [1094, 263, 81, 78] | /diagnostic |
| images/diagnostic-1.png | Diagnostic agricole par intelligence artificielle.png | [871, 779, 53, 35] | /diagnostic et /diagnostics |
| images/diagnostic-2.png | Diagnostic agricole par intelligence artificielle.png | [871, 823, 53, 34] | /diagnostic et /diagnostics |
| images/diagnostic-3.png | Diagnostic agricole par intelligence artificielle.png | [871, 868, 53, 34] | /diagnostic et /diagnostics |
| images/feuille-accueil.png | Tableau de bord ARD AL KHAIR.png | [349, 675, 82, 58] | /tableau-de-bord |
| icons/avatar.png | Cartographie des parcelles agricoles.png | [1446, 12, 45, 46] | En-tête commun |
| icons/globe.png | Cartographie des parcelles agricoles.png | [1197, 19, 29, 29] | En-tête commun |
| icons/help.png | Cartographie des parcelles agricoles.png | [1380, 13, 37, 39] | En-tête commun |
| icons/house.png | Cartographie des parcelles agricoles.png | [375, 10, 46, 46] | En-tête commun |
| icons/bell.png | Cartographie des parcelles agricoles.png | [1316, 5, 47, 50] | En-tête commun |

### Typographie et limitations

Les PNG ne contiennent pas de métadonnées permettant d’identifier avec certitude la police. Barlow Semi Condensed a été retenue pour sa chasse et ses chiffres étroits. Les quatre graisses 400, 500, 600 et 700 sont chargées localement en WOFF2. La licence SIL Open Font License accompagne les fichiers dans src/assets/fonts/LICENSE. Les icônes du menu et plusieurs pictogrammes météo restent des tracés SVG approchés. Les légendes présentes sur les cartes satellites et les titres des bannières sont incrustés dans les fichiers fournis.

## Phase 4 — Tableau de bord

Les extractions utilisées par cette route sont dans src/assets/images/dashboard/. Le relevé individuel indique le fichier, le rectangle source exact et les dimensions. Les illustrations sont vérifiées sur la capture native et dans le navigateur. La bannière conserve son lettrage d’origine.

[Inventaire individuel des assets du tableau de bord](validation/phase-4/18-tableau-de-bord/ASSET_REPORT.md)

## Phase 4.2 — Mes exploitations

Cinq terrains distincts et leurs pictogrammes sont enregistrés dans src/assets/images/exploitations/. Les vues sont des illustrations de démonstration extraites du template original. Les contours et marqueurs sont redessinés dans Angular.

[Rectangles source, dimensions, méthode et limites](validation/phase-4/11-exploitations/ASSET_REPORT.md)

## Phase 4.2.1 — restauration des cinq terrains

Les cinq illustrations existantes ont été restaurées à leur résolution native. Les masques, les provenances et les limitations sont détaillés dans le [rapport des assets](validation/phase-4/11-exploitations/refinement/ASSET_REPORT.md).

## Phase 4.3 — Ferme Al Atlas

Le dossier src/assets/images/ferme-al-atlas/ regroupe le terrain illustratif restauré, les pictogrammes isolés et les illustrations de synthèse. Les contours SVG sont stockés séparément dans atlas-geometry.ts.

[Extraction, restauration et provenance des assets](validation/phase-4/10-ferme/ASSET_REPORT.md)

## Phase 4.7 — Gestion des cultures

Illustrations et commandes extraites individuellement du template 05 dans src/assets/images/cultures/. Le tableau de provenance et de dimensions se trouve dans validation/phase-4/05-cultures/ASSET_REPORT.md.
