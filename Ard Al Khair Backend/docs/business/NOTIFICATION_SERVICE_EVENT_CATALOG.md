# Catalogue des événements — Notification Service
# ARD AL KHAIR · Version 1.0 · Statut : PROPOSÉ — EN ATTENTE DE VALIDATION

---

## Conventions

| Champ | Description |
|---|---|
| **ID** | Identifiant stable de l'événement |
| **Service producteur** | Service émettant l'événement |
| **Statut intégration** | OPÉRATIONNEL / À IMPLÉMENTER / PRODUCTEUR FUTUR |
| **Version contrat** | v1 (proposée) |
| **Priorité** | INFO / AVERTISSEMENT / CRITIQUE |
| **Type notification** | DIAGNOSTIC / IRRIGATION / CAPTEUR / INTERVENTION / METEO |
| **Destinataires** | AGRICULTEUR / CONSEILLER_AGRICOLE |
| **Clé déduplication** | Schéma de construction de la clé d'idempotence |

---

## Domaine : Maladies (Disease Service)

### EVT-DIS-001 — Analyse de photo terminée
- **Nom** : `ANALYSE_PHOTO_TERMINEE`
- **Service producteur** : Disease Service
- **Statut intégration** : PRODUCTEUR FUTUR (service non encore développé)
- **Déclencheur métier** : Le modèle IA a produit une prédiction pour une photo soumise par un agriculteur.
- **Données nécessaires** : `analyseId` (UUID), `parcelleId` (UUID), `typeAnalyse` (string), `etatAnalyse` (HYPOTHESE_A_CONFIRMER | EN_COURS | VALIDE | REJETE), `scorePrediction` (Double), `classePrediction` (String), `dateAnalyse` (Instant)
- **Destinataires** : AGRICULTEUR propriétaire de la parcelle + CONSEILLER_AGRICOLE affecté
- **Type notification** : DIAGNOSTIC
- **Priorité** : AVERTISSEMENT si etatAnalyse=HYPOTHESE_A_CONFIRMER, INFO si VALIDE
- **Conditions de diffusion** : etatAnalyse != EN_COURS (l'analyse doit être terminée)
- **Conditions d'annulation** : Aucune après émission
- **Clé déduplication** : `disease-service:ANALYSE_PHOTO_TERMINEE:{analyseId}:v1`
- **Référence ressource** : `analyseId`
- **Action proposée à l'utilisateur (agriculteur)** : « Consulter le diagnostic » → lien vers /diagnostic/{analyseId}
- **Action proposée (conseiller)** : « Valider la prédiction » → lien vers validation de l'analyse
- **Note** : La validation reste obligatoire pour le conseiller (diagramme UML, note explicite)
- **Statut** : Proposé

---

### EVT-DIS-002 — Prédiction validée par le conseiller
- **Nom** : `PREDICTION_VALIDEE`
- **Service producteur** : Disease Service
- **Statut intégration** : PRODUCTEUR FUTUR
- **Déclencheur métier** : Le conseiller a confirmé la prédiction de maladie (DecisionAvis = CONFIRME).
- **Données nécessaires** : `analyseId`, `parcelleId`, `conseillerIdValideBy`, `malladieCode`, `dateAvis`
- **Destinataires** : AGRICULTEUR propriétaire de la parcelle
- **Type notification** : DIAGNOSTIC
- **Priorité** : CRITIQUE si maladie grave (définie par Disease Service), sinon AVERTISSEMENT
- **Clé déduplication** : `disease-service:PREDICTION_VALIDEE:{analyseId}:v1`
- **Action proposée** : « Consulter le traitement recommandé »
- **Statut** : Proposé

---

### EVT-DIS-003 — Prédiction rejetée par le conseiller
- **Nom** : `PREDICTION_REJETEE`
- **Service producteur** : Disease Service
- **Statut intégration** : PRODUCTEUR FUTUR
- **Déclencheur métier** : Le conseiller a infirmé la prédiction (DecisionAvis = NON_CONFIRME).
- **Données nécessaires** : `analyseId`, `parcelleId`, `remarque`, `dateAvis`
- **Destinataires** : AGRICULTEUR propriétaire de la parcelle
- **Type notification** : DIAGNOSTIC
- **Priorité** : INFO
- **Clé déduplication** : `disease-service:PREDICTION_REJETEE:{analyseId}:v1`
- **Action proposée** : « Soumettre une nouvelle photo »
- **Statut** : Proposé

---

### EVT-DIS-004 — Nouvelle photo requise
- **Nom** : `NOUVELLE_PHOTO_REQUISE`
- **Service producteur** : Disease Service
- **Statut intégration** : PRODUCTEUR FUTUR
- **Déclencheur métier** : La photo soumise est inexploitable (DecisionAvis = PHOTO_INEXPLOITABLE) ou la qualité est insuffisante.
- **Données nécessaires** : `analyseId`, `parcelleId`, `motif`, `dateAvis`
- **Destinataires** : AGRICULTEUR propriétaire de la parcelle
- **Type notification** : DIAGNOSTIC
- **Priorité** : AVERTISSEMENT
- **Clé déduplication** : `disease-service:NOUVELLE_PHOTO_REQUISE:{analyseId}:v1`
- **Action proposée** : « Soumettre une nouvelle photo »
- **Statut** : Proposé

---

## Domaine : Irrigation (Irrigation Service)

### EVT-IRR-001 — Décision d'irrigation calculée
- **Nom** : `DECISION_IRRIGATION_CALCULEE`
- **Service producteur** : Irrigation Service
- **Statut intégration** : PRODUCTEUR FUTUR (service non encore développé)
- **Déclencheur métier** : Le moteur IA a calculé une décision d'irrigation (ResultatDecision = OUI, NON, DONNEES_INSUFFISANTES).
- **Données nécessaires** : `demandeId` (UUID), `parcelleId` (UUID), `resultatDecision` (OUI|NON|DONNEES_INSUFFISANTES), `dateDecision`, `horizon` (Integer), `dose` (Double), `motif` (String)
- **Destinataires** : AGRICULTEUR + CONSEILLER_AGRICOLE affecté si résultat = OUI (validation requise)
- **Type notification** : IRRIGATION
- **Priorité** : AVERTISSEMENT si OUI, INFO si NON, AVERTISSEMENT si DONNEES_INSUFFISANTES
- **Conditions de diffusion** : resultatDecision est défini
- **Clé déduplication** : `irrigation-service:DECISION_IRRIGATION_CALCULEE:{demandeId}:v1`
- **Action proposée (conseiller)** : « Valider la décision d'irrigation »
- **Action proposée (agriculteur si NON)** : « Consulter la recommandation »
- **Note** : La décision calculée est une proposition. La validation du conseiller est obligatoire avant planification (diagramme UML).
- **Statut** : Proposé

---

### EVT-IRR-002 — Données insuffisantes pour le calcul
- **Nom** : `DONNEES_INSUFFISANTES_IRRIGATION`
- **Service producteur** : Irrigation Service
- **Statut intégration** : PRODUCTEUR FUTUR
- **Déclencheur métier** : Le calcul d'irrigation ne peut pas être réalisé faute de données météo ou de sol suffisantes (ResultatDecision = DONNEES_INSUFFISANTES, cas d'extension « Signaler les données insuffisantes » du diagramme).
- **Données nécessaires** : `demandeId`, `parcelleId`, `donneesManquantes` (liste), `dateSignalement`
- **Destinataires** : AGRICULTEUR + CONSEILLER_AGRICOLE
- **Type notification** : IRRIGATION
- **Priorité** : AVERTISSEMENT
- **Clé déduplication** : `irrigation-service:DONNEES_INSUFFISANTES_IRRIGATION:{demandeId}:v1`
- **Action proposée** : « Vérifier les capteurs et données météo »
- **Statut** : Proposé

---

### EVT-IRR-003 — Intervention d'irrigation planifiée
- **Nom** : `INTERVENTION_PLANIFIEE`
- **Service producteur** : Irrigation Service
- **Statut intégration** : PRODUCTEUR FUTUR
- **Déclencheur métier** : Une intervention d'irrigation a été planifiée après validation de la décision (EtatIntervention = PLANIFIEE).
- **Données nécessaires** : `interventionId` (UUID), `parcelleId`, `datePrevue` (LocalDate), `dose` (Double), `commentaire`
- **Destinataires** : AGRICULTEUR propriétaire
- **Type notification** : INTERVENTION
- **Priorité** : INFO
- **Comportement additionnel** : Déclenche la planification d'un rappel (voir RN-NOT-020).
- **Clé déduplication** : `irrigation-service:INTERVENTION_PLANIFIEE:{interventionId}:v1`
- **Action proposée** : « Consulter la planification »
- **Statut** : Proposé

---

### EVT-IRR-004 — Intervention annulée
- **Nom** : `INTERVENTION_ANNULEE`
- **Service producteur** : Irrigation Service
- **Statut intégration** : PRODUCTEUR FUTUR
- **Déclencheur métier** : Une intervention planifiée a été annulée (EtatIntervention = ANNULEE).
- **Données nécessaires** : `interventionId`, `parcelleId`, `motif`, `dateAnnulation`
- **Destinataires** : AGRICULTEUR propriétaire
- **Type notification** : INTERVENTION
- **Priorité** : INFO
- **Comportement additionnel** : Annule le rappel associé à cette intervention (voir RN-NOT-020, RN-NOT-021).
- **Clé déduplication** : `irrigation-service:INTERVENTION_ANNULEE:{interventionId}:v1`
- **Statut** : Proposé

---

### EVT-IRR-005 — Intervention réalisée
- **Nom** : `INTERVENTION_REALISEE`
- **Service producteur** : Irrigation Service
- **Statut intégration** : PRODUCTEUR FUTUR
- **Déclencheur métier** : L'intervention d'irrigation a été réalisée (EtatIntervention = REALISEE).
- **Données nécessaires** : `interventionId`, `parcelleId`, `dateRealisation`, `commentaire`
- **Destinataires** : AGRICULTEUR propriétaire
- **Type notification** : INTERVENTION
- **Priorité** : INFO
- **Comportement additionnel** : Annule le rappel s'il n'a pas encore été envoyé.
- **Clé déduplication** : `irrigation-service:INTERVENTION_REALISEE:{interventionId}:v1`
- **Statut** : Proposé

---

## Domaine : Capteurs (Sensor Service)

### EVT-SEN-001 — Mesure anormale détectée
- **Nom** : `MESURE_ANORMALE`
- **Service producteur** : Sensor Service
- **Statut intégration** : À IMPLÉMENTER (Sensor Service existe mais ne publie pas encore d'événements)
- **Déclencheur métier** : Une mesure dépasse un seuil défini par le propriétaire du capteur ou par configuration.
- **Données nécessaires** : `capteurId` (UUID), `parcelleId`, `type` (string), `valeur` (BigDecimal), `unite` (string), `seuilDepasse` (string : HAUT/BAS), `mesureeLe` (Instant)
- **Destinataires** : AGRICULTEUR propriétaire du capteur
- **Type notification** : CAPTEUR
- **Priorité** : AVERTISSEMENT (peut devenir CRITIQUE selon la magnitude — déterminé par Sensor Service)
- **Clé déduplication** : `sensor-service:MESURE_ANORMALE:{capteurId}:{mesureeLe}:v1`
- **Action proposée** : « Consulter les mesures du capteur »
- **Note** : Sensor Service (Capteur.java, Mesure.java) est implémenté. La logique de seuil et de publication d'événements est à développer dans Sensor Service.
- **Statut** : Proposé

---

### EVT-SEN-002 — Capteur indisponible
- **Nom** : `CAPTEUR_INDISPONIBLE`
- **Service producteur** : Sensor Service
- **Statut intégration** : À IMPLÉMENTER
- **Déclencheur métier** : Un capteur passe à l'état HORS_SERVICE ou ne transmet plus de mesures depuis un délai configurable.
- **Données nécessaires** : `capteurId`, `parcelleId`, `derniereMessure` (Instant), `etatCapteur` (EtatCapteur)
- **Destinataires** : AGRICULTEUR propriétaire
- **Type notification** : CAPTEUR
- **Priorité** : AVERTISSEMENT
- **Clé déduplication** : `sensor-service:CAPTEUR_INDISPONIBLE:{capteurId}:{dateDetection}:v1`
- **Action proposée** : « Vérifier le capteur »
- **Statut** : Proposé

---

### EVT-SEN-003 — Capteur rétabli
- **Nom** : `CAPTEUR_RETABLI`
- **Service producteur** : Sensor Service
- **Statut intégration** : À IMPLÉMENTER
- **Déclencheur métier** : Un capteur précédemment HORS_SERVICE ou MAINTENANCE reprend la transmission de mesures.
- **Données nécessaires** : `capteurId`, `parcelleId`, `dateRetablissement` (Instant)
- **Destinataires** : AGRICULTEUR propriétaire
- **Type notification** : CAPTEUR
- **Priorité** : INFO
- **Clé déduplication** : `sensor-service:CAPTEUR_RETABLI:{capteurId}:{dateRetablissement}:v1`
- **Statut** : Proposé

---

## Domaine : Accès et Comptes (Access Service)

### EVT-ACC-001 — Compte activé
- **Nom** : `COMPTE_ACTIVE`
- **Service producteur** : Access Service
- **Statut intégration** : À IMPLÉMENTER (Access Service dispose de l'Outbox V8)
- **Déclencheur métier** : Un compte agriculteur passe de EN_ATTENTE à ACTIF après vérification email.
- **Données nécessaires** : `compteId` (UUID), `role`, `dateActivation`
- **Destinataires** : L'agriculteur lui-même
- **Type notification** : INFO (type à créer ou réutiliser INTERVENTION — à valider)
- **Priorité** : INFO
- **Clé déduplication** : `access-service:COMPTE_ACTIVE:{compteId}:v1`
- **Action proposée** : « Compléter mon profil »
- **Note** : Access Service dispose déjà d'un Outbox (V8__access_outbox.sql). Ce type d'événement est un candidat naturel pour être publié via cet Outbox vers RabbitMQ, puis consommé par Notification Service.
- **Statut** : Proposé — à valider avec l'équipe Access Service

---

### EVT-ACC-002 — Compte bloqué par l'administrateur
- **Nom** : `COMPTE_BLOQUE`
- **Service producteur** : Access Service
- **Statut intégration** : À IMPLÉMENTER
- **Déclencheur métier** : Un administrateur bloque un compte.
- **Données nécessaires** : `compteId`, `dateBlockage`
- **Destinataires** : ADMINISTRATEUR uniquement (notification interne — à valider si pertinente)
- **Note** : La notification à l'utilisateur bloqué lui-même est questionnable (il ne peut plus consulter ses notifications). À valider.
- **Statut** : Proposé — pertinence à valider

---

## Événements hors périmètre V1

Les événements suivants sont identifiés mais exclus du périmètre V1 :

| Événement | Raison d'exclusion |
|---|---|
| Vérification email (Keycloak) | Géré nativement par Keycloak, ne pas dupliquer |
| Réinitialisation de mot de passe | Géré nativement par Keycloak |
| Inscription conseiller/administrateur | Workflow d'approbation administrative, hors périmètre Notification V1 |
| Alertes météo génériques | La page « Alertes climatiques » Angular utilise des données démo ; le service météo n'existe pas encore |
| Analyses de sol | ADR-011 : fonctionnalité en brouillon, pas de service producteur opérationnel |

---

## Résumé des producteurs

| Service | Statut | Nombre d'événements candidats V1 |
|---|---|---|
| Disease Service | PRODUCTEUR FUTUR | 4 |
| Irrigation Service | PRODUCTEUR FUTUR | 5 |
| Sensor Service | À IMPLÉMENTER | 3 |
| Access Service | À IMPLÉMENTER (Outbox disponible) | 2 |
| **Total** | | **14** |
