# Guide de Démonstration — ARD AL KHAIR

Ce guide permet de présenter les fonctionnalités principales de bout en bout sans manipulation technique complexe.

---

## 1. Démarrer la plateforme

```bash
./scripts/start-local-app.sh
```

Attendre l'ouverture ou ouvrir : **http://localhost:4200**

---

## 2. Parcours de démonstration recommandé (10 minutes)

### Étape 1 — Accueil & Authentification Keycloak
1. Présenter la page d'accueil (`http://localhost:4200/accueil`) et le sélecteur de langue (FR / EN / AR).
2. Cliquer sur **Créer un compte** (inscription Keycloak PKCE) ou **Connexion**.
   - Utiliser un compte de démonstration créé dans Keycloak; ne pas conserver son mot de passe dans ce guide.
3. Montrer la redirection automatique vers le **Tableau de bord** (`/tableau-de-bord`).

### Étape 2 — Création & gestion d'une parcelle
1. Aller dans **Exploitations & Parcelles → Parcelles** (`/parcelles`).
2. Créer une parcelle (ex. `Parcelle Démo Meknès`, `12.5 ha`, `Meknès`, latitude `33.8935`, longitude `-5.5473`, culture `Tomate` ou `Olivier`).
3. Compléter les paramètres agronomiques et enregistrer.
4. Cliquer sur **Consulter → Modifier la parcelle** pour démontrer la mise à jour et la persistance PostgreSQL.

### Étape 3 — Météo ECMWF IFS en temps réel
1. Aller dans **Météo & Prévisions** (`/meteo`).
2. Sélectionner la parcelle créée : les conditions actuelles estimées et les prévisions journalières issues d'Open-Meteo (`ECMWF IFS`) s'affichent en direct.

### Étape 4 — Irrigation intelligente
1. Aller dans **Irrigation intelligente** (`/irrigation`).
2. Sélectionner la parcelle et cliquer sur **Analyser la parcelle**.
3. Montrer le traitement asynchrone via RabbitMQ (`202 Accepted`), la journalisation de l'exécution et la politique de transparence scientifique (abstention supervisée lorsque les données SMAP/capteurs locaux sont incomplètes).

### Démonstration locale du module Irrigation

Chaque espace Irrigation dispose aussi d’un mode **MODE DÉMONSTRATION — DONNÉES SIMULÉES**, activable depuis le bouton en haut de page. Il ne nécessite aucun service backend d’irrigation une fois l’espace authentifié ouvert. L’authentification existante de l’espace agricole reste requise. Le mode connecté reste distinct et n’est pas remplacé.

- Les routes `/irrigation`, `/recalcul`, `/previsions-irrigation`, `/planification` et `/irrigations` partagent trois parcelles de scénario (tomates, blé, oliviers), la parcelle sélectionnée et le résultat de calcul.
- Les scénarios déterministes montrent ET₀, Kc, ETc, pluie supposée, besoin net, volume estimé et les hypothèses. Ils sont **pédagogiques**, sans mesures météo/SMAP réelles, sans confiance scientifique évaluée et sans commande d’équipement.
- Le recalcul permet de faire varier Kc et compare le besoin de référence au scénario ajusté.
- Le calendrier mensuel/hebdomadaire et le registre local permettent de créer, modifier, reporter, terminer (avec volume saisi distinct de l’estimation) et annuler des programmes. Les filtres et indicateurs d’historique se mettent à jour avec les opérations.
- Le mode, la parcelle sélectionnée et les programmes sont conservés dans le stockage local du navigateur. Les programmes terminés ou annulés restent dans le journal; aucune donnée ne part au backend.

Pour revenir aux données connectées, cliquer sur **Revenir au mode connecté**. Les pages métier ne basculent pas silencieusement en simulation si une requête backend échoue.

### Étape 5 — Diagnostic des maladies (IA `V7.6-E3`) & Rapport PDF
1. Aller dans **Diagnostic des maladies** (`/diagnostic`).
2. Sélectionner la parcelle et la culture (`Tomate`), puis importer une photo de feuille (ex. `Ard Al Khair frontend/src/assets/images/public/feuillage-tomate.jpg`).
3. Lancer l'analyse : afficher la prédiction `V7.6-E3`, le score de confiance, le Top 3 des hypothèses et la notice de révision humaine.
4. Cliquer sur **Générer le rapport PDF**, puis consulter **Analyses & Rapports** (`/rapports`), **Historique des diagnostics** (`/diagnostics`) et **Historique des activités** (`/historique-activites`).

### Étape 6 — Déconnexion sécurisée
1. Ouvrir le menu **Profil** en haut à droite → **Se déconnecter** → confirmer.
2. Montrer la redirection propre vers `/accueil` et le blocage de l'accès direct à `/tableau-de-bord`.
