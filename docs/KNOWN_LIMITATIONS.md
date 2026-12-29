# Limitations Connues — ARD AL KHAIR

## 1. Limitations scientifiques & données opérationnelles (par conception)

- **Moteur d'irrigation (`irrigation-engine`)** : En l'absence d'historique SMAP régional complet (512 jours) et de mesures locales d'humidité racinaire qualifiées, le moteur applique sa politique scientifique stricte et retourne une **abstention supervisée** (`NO_SCIENTIFIC_RESULT` / `Validation humaine requise`) au lieu de générer de fausses recommandations.
- **Moteur de diagnostic des maladies (`disease-ai-service` `V7.6-E3`)** : Le modèle fonctionne en mode **supervisé** (`production_ready: false`, `autonomous_diagnosis_authorized: false`, `human_review_required: true`). Il retourne le Top 3 des hypothèses et s'abstient automatiquement tant que la calibration terrain marocaine n'est pas confirmée.
- **Catalogue de cultures `V7.6-E3`** : Le modèle supporte 14 cultures PlantVillage (Pomme, Myrtille, Cerisier, Maïs, Raisin, Oranger, Pêcher, Poivron, Pomme de terre, Framboisier, Soja, Courge, Fraisier, Tomate). L'Olivier n'est pas dans ce jeu de classes.
- **Confirmation humaine des diagnostics** : Le bouton de validation/rejet humain d'un diagnostic est réservé au rôle `CONSEILLER_AGRICOLE` (l'agriculteur peut consulter le résultat, générer un rapport PDF et transmettre le dossier à un conseiller par email).

## 2. Limitations fonctionnelles Frontend

- **Gestion UI des capteurs (`/capteurs`, `/supervision`, `/mesures`)** : Les écrans sont maintenant raccordés aux API persistées. Création, modification, suppression et association/désassociation sont implémentées dans le code; une migration V3 autorise un capteur sans parcelle. Le mode démonstration est local et identifié. Une connexion physique, un battement de cœur matériel et la réception réelle de mesures ne sont pas attestés par l'enregistrement d'un appareil. Les nouveaux parcours n'ont pas encore été validés en navigateur sur les images reconstruites.
- **Vues de démonstration statiques** : Les pages `/exploitations`, `/cultures`, `/interventions` et `/mesures` présentent des données de démonstration statiques (`Ferme Al Atlas`, parcelles `P-01`–`P-21`) et ne sont pas encore raccordées aux parcelles créées dynamiquement dans `/parcelles`.
- **Cartographie `/parcelles`** : L'écran affiche la liste et la fiche détaillée des parcelles avec coordonnées GPS, sans rendu cartographique interactif.
- **Route `/historique`** : Elle redirige désormais vers `/historique-activites`; ce changement a été compilé avec Angular mais pas encore retesté en navigateur.
- **Tests E2E CJS historiques (`Ard Al Khair frontend/tests/*.cjs`)** : `playwright` est désormais déclaré comme dépendance de développement. Leur nouvelle exécution sur une stack complète reste à faire.
