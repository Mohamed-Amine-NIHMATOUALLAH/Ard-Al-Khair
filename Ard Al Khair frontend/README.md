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

Les valeurs de démonstration vivent dans les fichiers `*-data.ts`. Les filtres et actions des écrans non raccordés s’exécutent côté navigateur. La planification, les historiques et le diagnostic utilisent des données d’exemple. L’image importée pour le diagnostic reste dans le navigateur.

### Parcel Service

La fiche **Ferme Al Atlas** est raccordée au CRUD du `parcel-service` : elle charge, crée, modifie et supprime les parcelles via `GET`, `POST`, `PUT` et `DELETE /api/v1/parcels`. Le service est protégé par Keycloak : le bouton de connexion utilise Authorization Code + PKCE du client `ard-frontend`. L’API est appelée via `/api` : proxy Angular en développement et reverse proxy Nginx dans Compose. Pour démarrer toute la pile, utiliser `docker compose --profile parcel up --build --wait` depuis la racine, avec l’environnement backend configuré. Les écrans cartographiques secondaires, diagnostics et cultures restent des données de démonstration.


