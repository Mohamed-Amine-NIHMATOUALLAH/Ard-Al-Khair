# ARD AL KHAIR frontend

SPA Angular en français, anglais et arabe. Les 24 pages agricoles historiques sont accessibles dans l’espace Agriculteur. Les espaces Conseiller et Administrateur, les pages publiques et les pages personnelles utilisent le même point d’entrée Angular.

## Démarrage

Prérequis : Node.js 20.19 ou supérieur dans la branche 20, npm.

```powershell
npm ci
npm start -- --host 127.0.0.1 --port 4200
```

Ouvrir `http://127.0.0.1:4200/accueil`. Les pages privées exigent un profil actif vérifié après la connexion Keycloak. Le Dashboard est choisi à partir du profil retourné par Access Service. Les paramètres d’URL ne changent pas le rôle.

Avec Keycloak ou Access Service indisponible, arrêter le serveur normal et lancer la recette locale dans ce même dossier :

```powershell
npm start -- --configuration preview --host 127.0.0.1 --port 4200
```

Le sélecteur du bandeau choisit un contexte fictif par onglet. Il propose les trois acteurs, un compte multi-rôle fictif et un scénario sans session. Cette configuration utilise les mêmes composants Angular, neutralise OIDC et bloque les requêtes HTTP de l’application. Son serveur n’active pas le proxy API. Elle s’active à la compilation et son implémentation est exclue du build de production.

`npm run build -- --configuration production` génère `dist/ard-al-khair/browser`. En hébergement statique, configurer le repli Angular vers `index.html` pour les liens directs et l’acheminement des API. La configuration OIDC actuelle vise le Keycloak local sur le port 9090. Une installation distante doit définir et vérifier son URL de realm, son client public et les URI de redirection.

## Organisation

- `src/app/pages.ts` associe les routes aux modules et au menu.
- `src/app/page-components.ts` associe chaque route à son composant chargé à la demande. Les vues résident dans `src/app/pages/` et `src/app/parcelles/`. Les panneaux communs et les données de démonstration par domaine sont dans `src/app/screen/`.
- `src/assets/images` contient les éléments visuels dérivés des maquettes. Le manifeste indique leur provenance.
- `VALIDATION_REPORT.md` conserve les résultats de la validation historique et les écarts observés.

## Intégration Spring Boot

En mode normal, le profil et la session s’appuient sur Access Service. Un client de notifications existe et son accès dépend du routage API du déploiement. Les écrans de diagnostic, de planification et de gestion des comptes utilisent encore des données d’exemple. L’image importée pour le diagnostic reste dans le navigateur. Après une demande de nouvelle photo, la reprise du dossier dépend du flux d’analyse backend. L’avis d’irrigation du conseiller est consultatif et la confirmation revient à l’agriculteur.

## Architecture et vérification responsive

Les 24 routes métier partagent le même Header et la même Sidebar pendant la navigation. Les scripts de recette écrivent leurs résultats et captures dans le dossier local `validation/`.

Avec le frontend démarré, exécuter `node tests/layout.cjs` pour mesurer les dix résolutions et générer les captures. Exécuter `node tests/layout.cjs --navigation` pour tester la navigation et produire les vidéos. Le script utilise Playwright et Chromium. ARD_BASE_URL, PLAYWRIGHT_MODULE et CHROME_BIN permettent de sélectionner le serveur et les outils installés.

Pour installer l’outillage de test dans un dossier séparé, utiliser `npm install playwright` puis `npx playwright install chromium` dans ce dossier et définir `PLAYWRIGHT_MODULE` sur le chemin du module.

- `node tests/regressions.cjs` utilise un bundle preview. Générer ce bundle avec `npm run build -- --configuration preview` avant de lancer le test.
- `node tests/business-controls.cjs`, `node tests/route-navigation.cjs` et `node tests/language-coverage.cjs` utilisent le serveur preview indiqué par `ARD_BASE_URL`.
- `node tests/soil-contract.cjs` compare le formulaire de sol au contrat versionné dans le dépôt. Il ne sollicite aucun serveur.
