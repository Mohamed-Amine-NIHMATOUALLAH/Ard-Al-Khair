# Matrice de traçabilité UML — Notification Service
# ARD AL KHAIR · Version 1.0 · Statut : PROPOSÉ — EN ATTENTE DE VALIDATION

---

## Conventions

| Colonne | Description |
|---|---|
| **Élément UML** | Classe, attribut, énumération ou cas d'utilisation du diagramme |
| **Source** | Diagramme de référence (CDU = cas d'utilisation, DC = diagramme de classes) |
| **Adaptation** | Explication si l'élément UML a été adapté pour le contexte microservices |
| **Statut** | CONSERVÉ / ADAPTÉ / EXCLU / PROPOSÉ |

---

## Éléments du diagramme de classes — Domaine Notifications

### Classe `Evenement`

| Attribut UML | Type UML | Adaptation microservices | Composant cible | Statut |
|---|---|---|---|---|
| `id` | Long | → `uuid` (UUID, convention projet) | `inbox_evenement.id` | ADAPTÉ |
| `type` | String | → `type_evenement varchar(64)` | `inbox_evenement.type_evenement` | CONSERVÉ |
| `dateCreation` | LocalDateTime | → `timestamptz` UTC | `inbox_evenement.cree_a` | ADAPTÉ (UTC) |
| `referenceObjet` | String | Conservé | `inbox_evenement.reference_objet` | CONSERVÉ |
| Relation `déclenche` → Notification | 0..* | Conservée logiquement | Lien `notification.source_evenement_id` | CONSERVÉ |

**Adaptation** : `id Long` remplacé par `uuid` pour cohérence avec Compte.java, Parcelle.java, Capteur.java. `LocalDateTime` remplacé par `Instant` UTC (timestamptz) conforme aux migrations existantes.

---

### Classe `Notification`

| Attribut UML | Type UML | Adaptation microservices | Composant cible | Statut |
|---|---|---|---|---|
| `id` | Long | → `uuid` | `notification.id` | ADAPTÉ |
| `titre` | String | → `titre_key` (clé traduction) | `notification.titre_key` | ADAPTÉ (i18n) |
| `nom` | String | Redondant avec titre_key — exclu | — | EXCLU (doublon) |
| `message` | String | → `message_key` (clé traduction) | `notification.message_key` | ADAPTÉ (i18n) |
| `dateCreation` | LocalDateTime | → `timestamptz` UTC | `notification.date_creation` | ADAPTÉ (UTC) |
| `statut` | — (non spécifié) | → enum StatutNotification | `notification.statut` | PROPOSÉ |
| `destinataireId` | — (absent UML) | Ajouté pour isolation | `notification.destinataire_id` | PROPOSÉ (nécessaire) |
| `dateLecture` | — (absent UML) | Ajouté pour cycle de vie | `notification.date_lecture` | PROPOSÉ (nécessaire) |
| `version` | — (absent UML) | Ajouté pour optimistic locking | `notification.version` | PROPOSÉ (nécessaire) |
| `sourceEvenementId` | — (absent UML) | Ajouté pour traçabilité | `notification.source_evenement_id` | PROPOSÉ (nécessaire) |
| `parametresJson` | — (absent UML) | Ajouté pour i18n | `notification.parametres_json` | PROPOSÉ (nécessaire) |

---

### Énumération `TypeNotification`

| Valeur UML | Adaptation | Statut |
|---|---|---|
| `DIAGNOSTIC` | Conservée | CONSERVÉ |
| `IRRIGATION` | Conservée | CONSERVÉ |
| `METEO` | Conservée | CONSERVÉ |
| `CAPTEUR` | Conservée | CONSERVÉ |
| `INTERVENTION` | Conservée | CONSERVÉ |

**Note** : L'énumération est directement issue du diagramme de classes. Aucune adaptation.

---

### Énumération `CanalNotification`

| Valeur UML | Statut V1 |
|---|---|
| `APPLICATION` | ✅ Implémenté V1 |
| `EMAIL` | ⚠️ Modèle préservé, non implémenté V1 |
| `SMS` | ⚠️ Modèle préservé, non implémenté V1 |
| `MOBILE` | ⚠️ Modèle préservé, non implémenté V1 |

**Note** : L'énumération est issue du diagramme de classes. Le modèle de données préserve toutes les valeurs pour éviter une migration future, mais V1 n'implémente que `APPLICATION`.

---

## Éléments du diagramme de cas d'utilisation — Domaine Suivi

| Cas d'utilisation UML | Acteurs UML | Cas d'utilisation Notification Service | Statut |
|---|---|---|---|
| Consulter les notifications et les rapports | Agriculteur, Conseiller agricole | UC-NOT-001, UC-NOT-002, UC-NOT-003 | CONSERVÉ (décomposé) |

**Adaptation** : Le cas d'utilisation UML « Consulter les notifications et les rapports » est unique et agrège consultation de notifications et de rapports. Pour Notification Service, seule la partie notification est prise en charge. La partie « rapports » appartient à un autre service (History Service, port 8087 selon steering).

---

## Éléments des autres domaines référencés par Notification Service

### Domaine Maladies

| Élément UML | Référence dans Notification Service | Adaptation |
|---|---|---|
| `Analyse.id` | `notification.reference_objet` | Référence logique, pas de FK |
| `EtatAnalyse.HYPOTHESE_A_CONFIRMER` | Déclencheur EVT-DIS-001 (notification conseiller) | Pas de copie de la valeur dans Notification Service |
| `DecisionAvis.CONFIRME` | Déclencheur EVT-DIS-002 | Idem |
| `DecisionAvis.PHOTO_INEXPLOITABLE` | Déclencheur EVT-DIS-004 | Idem |
| `Prediction` | Information dans parametres_json | Jamais copiée comme entité |

---

### Domaine Irrigation

| Élément UML | Référence dans Notification Service | Adaptation |
|---|---|---|
| `DemandeIrrigation.id` | `notification.reference_objet` | Référence logique |
| `EtatDemandeIrrigation.EN_ATTENTE` | Déclencheur EVT-IRR-001 | |
| `ResultatDecision.DONNEES_INSUFFISANTES` | Déclencheur EVT-IRR-002 | |
| `Intervention.datePrevue` | Utilisé pour planification du rappel | Transmis dans l'événement |
| `EtatIntervention.PLANIFIEE` | Déclencheur EVT-IRR-003 | |
| `EtatIntervention.ANNULEE` | Déclencheur EVT-IRR-004 | |

---

### Domaine Capteurs

| Élément UML | Référence dans Notification Service | Adaptation |
|---|---|---|
| `Capteur.id` | `notification.reference_objet` | Référence logique |
| `EtatCapteur.HORS_SERVICE` | Déclencheur EVT-SEN-002 | |
| `Mesure.valeur` | Dans parametres_json uniquement | Pas d'entité Mesure dans Notification |

---

### Domaine Accès

| Élément UML | Référence dans Notification Service | Adaptation |
|---|---|---|
| `Compte.id` | `notification.destinataire_id` | Référence logique (UUID), pas de FK |
| `Role.AGRICULTEUR` | Utilisé pour routage des notifications | Lu depuis le JWT |
| `Role.CONSEILLER_AGRICOLE` | Utilisé pour routage des notifications de validation | |
| `StatutCompte` | Vérifié à chaque requête via Access Service | |
| `Session` | Concept porté par Keycloak — non reproduit dans Notification Service | EXCLU |
| `Droit` | Droits métier Access Service — non reproduits | EXCLU |

---

## Éléments UML non repris dans Notification Service

| Élément | Domaine | Raison d'exclusion |
|---|---|---|
| `Ferme`, `Parcelle`, `Culture` | Parcelles | Responsabilité de Parcel Service. Notification Service utilise uniquement parcelleId comme référence logique. |
| `Modele`, `Photo`, `AvisExpert` | Maladies | Responsabilité de Disease Service. |
| `EtatSol`, `DonneeMétéo`, `PrevisionHumidite`, `Decision` | Irrigation | Responsabilité de Irrigation Service. |
| `Trace`, `VersionResultat` | Historique | Responsabilité de History Service (port 8087). |
| `AuthentificationRecente`, `IdentiteKeycloak` | Accès | Gérés par Access Service et Keycloak. |

---

## Résumé de la traçabilité

| Règle métier | Cas d'utilisation | Élément UML | Composant prévu | Critère d'acceptation | Test prévu | Statut |
|---|---|---|---|---|---|---|
| RN-NOT-001 | UC-NOT-006 | Evenement | ConsommateurEvenements | AC-NOT-018, AC-NOT-021 | Test intégration consommateur | Proposé |
| RN-NOT-006 | UC-NOT-001, 002 | Notification.destinataireId | NotificationController | AC-NOT-008 | Test tranche WebMvc | Proposé |
| RN-NOT-010 | UC-NOT-006 | Notification.statut | ServiceNotifications | AC-NOT-022 | Test unitaire domaine | Proposé |
| RN-NOT-015 | UC-NOT-001 | TypeNotification | Notification | AC-NOT-003 | Test unitaire + WebMvc | Confirmé |
| RN-NOT-017 | Scénario 1, 2 | EtatAnalyse (UML Maladies) | ConsommateurEvenements | AC-NOT-025 | Test intégration | Confirmé |
| RN-NOT-018 | UC-NOT-006 | inbox_evenement | JpaInboxRepository | AC-NOT-019 | Test Testcontainers | Proposé |
| RN-NOT-020 | Scénario 5, 6 | Intervention.datePrevue | ServiceRappels | AC-NOT-026, 027 | Test unitaire + TC | Proposé |
| RN-NOT-026 | Tous UC | titre_key / message_key | Notification | AC-NOT-022 | Test unitaire | Proposé |
