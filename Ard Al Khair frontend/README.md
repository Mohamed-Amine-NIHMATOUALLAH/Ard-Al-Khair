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


