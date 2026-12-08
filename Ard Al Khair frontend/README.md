# ARD AL KHAIR frontend

Application Angular standalone en français. Les 24 maquettes de référence sont accessibles via le menu et la recherche. Les variantes ont chacune une URL. L’inventaire fournit la correspondance avec les fichiers de référence.

## Démarrage

Prérequis : Node.js 20.19 ou supérieur dans la branche 20, npm.

```powershell
npm install
npm start
```

Ouvrir `http://localhost:4200`. Pour compiler le projet avec la configuration de production, exécuter `npm run build`. Le résultat est généré dans `dist/ard-al-khair/browser`. En hébergement statique, configurer le repli vers `index.html` pour les routes Angular.

## Organisation

- `src/app/pages.ts` associe les routes aux modules et au menu.
- `src/app/page-components.ts` associe chaque route à son composant chargé à la demande. Les vues résident dans `src/app/pages/` et `src/app/parcelles/`. Les panneaux communs et les données de démonstration par domaine sont dans `src/app/screen/`.
- `src/assets/images` contient les éléments visuels dérivés des maquettes. Le manifeste indique leur provenance.
- `VALIDATION_REPORT.md` indique les contrôles exécutés et les écarts observés.

## Intégration Spring Boot

Les valeurs de démonstration vivent dans les fichiers `*-data.ts`. Les futurs adaptateurs HTTP pourront transformer les DTO Spring Boot en modèles d’interface. Les filtres et actions s’exécutent actuellement côté navigateur. La planification, les historiques et le diagnostic utilisent des données d’exemple. L’image importée pour le diagnostic reste dans le navigateur.

## Architecture et vérification responsive

Les 24 routes métier partagent une enveloppe Angular persistante. Voir [l’architecture](validation/standardisation/global/ARCHITECTURE_AFTER.md), [les dimensions](validation/standardisation/global/DESIGN_SYSTEM.md) et [le rapport de validation](validation/standardisation/global/RAPPORT_FINAL.md).

Avec le frontend démarré, exécuter `node tests/layout.cjs` pour mesurer les dix résolutions et générer les captures. Exécuter `node tests/layout.cjs --navigation` pour tester la navigation et produire les vidéos. Le script utilise Playwright et Chromium. ARD_BASE_URL, PLAYWRIGHT_MODULE et CHROME_BIN permettent de sélectionner le serveur et les outils installés.

Les tests utilisent Playwright et un navigateur Chromium installé. Pour une installation de développement dédiée, installer playwright puis son navigateur avec npx playwright install chromium. Les autres contrôles sont node tests/regressions.cjs (sur la compilation de production), node tests/business-controls.cjs, node tests/route-navigation.cjs et node tests/language-coverage.cjs (sur le serveur ARD_BASE_URL).
