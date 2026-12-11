# Critères d'acceptation — Notification Service
# ARD AL KHAIR · Version 1.0 · Statut : PROPOSÉ — EN ATTENTE DE VALIDATION

---

## Format utilisé

Les critères suivent le format **Given / When / Then** (BDD) et le format **EARS** (Easy Approach to Requirements Syntax) lorsqu'applicable.

---

## Consultation des notifications (UC-NOT-001)

**AC-NOT-001** — Liste complète
> GIVEN un compte ACTIF avec 5 notifications
> WHEN GET /api/v1/notifications avec JWT valide
> THEN HTTP 200, body contient une page avec 5 notifications, triées par dateCreation DESC

**AC-NOT-002** — Pagination
> GIVEN 25 notifications existantes
> WHEN GET /api/v1/notifications?page=0&taille=10
> THEN HTTP 200, 10 notifications retournées, champ total=25

**AC-NOT-003** — Filtre par type
> GIVEN 3 notifications DIAGNOSTIC et 2 IRRIGATION
> WHEN GET /api/v1/notifications?type=DIAGNOSTIC
> THEN HTTP 200, 3 notifications retournées, toutes de type DIAGNOSTIC

**AC-NOT-004** — Filtre par statut lu/non lu
> GIVEN 4 notifications NON_LUE et 3 LUE
> WHEN GET /api/v1/notifications?statut=NON_LUE
> THEN HTTP 200, 4 notifications retournées

**AC-NOT-005** — Page vide sans erreur
> GIVEN aucune notification pour le compte authentifié
> WHEN GET /api/v1/notifications
> THEN HTTP 200, body contient une page vide (liste vide, total=0), pas de 404

**AC-NOT-006** — Compte BLOQUE
> GIVEN un JWT valide d'un compte BLOQUE
> WHEN GET /api/v1/notifications
> THEN HTTP 403, Problem Details avec type et detail explicites

**AC-NOT-007** — JWT absent
> GIVEN une requête sans en-tête Authorization
> WHEN GET /api/v1/notifications
> THEN HTTP 401

**AC-NOT-008** — Isolation entre utilisateurs
> GIVEN deux comptes A et B, chacun avec des notifications
> WHEN A appelle GET /api/v1/notifications
> THEN HTTP 200, seules les notifications de A sont retournées

---

## Compteur non lues (UC-NOT-003)

**AC-NOT-009** — Compteur exact
> GIVEN 3 notifications NON_LUE et 2 LUE pour le compte A
> WHEN GET /api/v1/notifications/unread-count avec JWT de A
> THEN HTTP 200, body `{"count": 3}`

**AC-NOT-010** — Compteur zéro
> GIVEN aucune notification NON_LUE
> WHEN GET /api/v1/notifications/unread-count
> THEN HTTP 200, body `{"count": 0}`, pas de 404

---

## Lecture individuelle (UC-NOT-004)

**AC-NOT-011** — Première lecture
> GIVEN une notification NON_LUE appartenant à A
> WHEN PATCH /api/v1/notifications/{id}/read avec JWT de A
> THEN HTTP 200, statut=LUE, dateLecture renseignée (UTC), version incrémentée

**AC-NOT-012** — Idempotence lecture
> GIVEN une notification LUE avec dateLecture=T1
> WHEN PATCH /api/v1/notifications/{id}/read à nouveau
> THEN HTTP 200, dateLecture reste T1 (inchangée)

**AC-NOT-013** — Accès refusé à notification d'un tiers
> GIVEN notification N appartenant à B
> WHEN A appelle PATCH /api/v1/notifications/{idN}/read
> THEN HTTP 403 (pas 404 pour éviter l'énumération)

**AC-NOT-014** — Notification inexistante
> GIVEN un UUID inconnu
> WHEN PATCH /api/v1/notifications/{idInconnu}/read
> THEN HTTP 404, Problem Details

---

## Lecture collective (UC-NOT-005)

**AC-NOT-015** — Lecture collective
> GIVEN 5 notifications NON_LUE et 2 LUE pour A
> WHEN PATCH /api/v1/notifications/read-all avec JWT de A
> THEN HTTP 200, body `{"updated": 5}`, les 5 sont LUE, les 2 LUE ont leur dateLecture inchangée

**AC-NOT-016** — Lecture collective sans notifications NON_LUE
> GIVEN 0 notification NON_LUE pour A
> WHEN PATCH /api/v1/notifications/read-all
> THEN HTTP 200, body `{"updated": 0}`, pas d'erreur

**AC-NOT-017** — Isolation lecture collective
> GIVEN 3 notifications NON_LUE de A et 2 de B
> WHEN A appelle PATCH /api/v1/notifications/read-all
> THEN les 3 de A passent LUE, les 2 de B restent NON_LUE

---

## Création par événement (UC-NOT-006)

**AC-NOT-018** — Création par événement valide
> GIVEN un message RabbitMQ valide de type ANALYSE_PHOTO_TERMINEE
> WHEN le consommateur le traite
> THEN une notification est créée avec statut NON_LUE, inbox TRAITE, message acquitté

**AC-NOT-019** — Idempotence événement
> GIVEN un événement avec cléIdempotence C déjà TRAITE dans inbox
> WHEN le même message est reçu une deuxième fois
> THEN aucune nouvelle notification n'est créée, message acquitté silencieusement

**AC-NOT-020** — Message invalide → dead-letter
> GIVEN un message malformé (champs obligatoires manquants)
> WHEN N tentatives échouent (N configurable)
> THEN le message est transféré en dead-letter, alerte technique consignée

**AC-NOT-021** — Origine inconnue
> GIVEN un message dont le serviceProducteur est inconnu
> WHEN le consommateur le reçoit
> THEN le message est rejeté en dead-letter, aucune notification créée

---

## Règles métier créées par événement

**AC-NOT-022** — Statut initial
> WHEN une notification est créée depuis un événement
> THEN son statut est NON_LUE et dateLecture est null

**AC-NOT-023** — Référence immuable
> GIVEN une notification créée depuis l'événement E avec sourceEvenementId=UUID-X
> WHEN la notification est lue ou modifiée
> THEN sourceEvenementId reste UUID-X

**AC-NOT-024** — Priorité issue du producteur
> GIVEN un événement portant priorite=CRITIQUE
> WHEN la notification est créée
> THEN sa priorité est CRITIQUE

---

## Validation du conseiller (RN-NOT-017)

**AC-NOT-025** — Notification de validation non bloquante
> GIVEN une prédiction HYPOTHESE_A_CONFIRMER pour parcelle P
> WHEN l'événement ANALYSE_PHOTO_TERMINEE est reçu
> THEN une notification AVERTISSEMENT est créée pour le conseiller affecté
> AND le statut de l'analyse dans Disease Service reste inchangé

---

## Rappels (RN-NOT-020 à 022)

**AC-NOT-026** — Rappel planifié
> GIVEN un événement INTERVENTION_PLANIFIEE pour datePrevue=T (dans le futur)
> WHEN l'événement est traité
> THEN un rappel est planifié pour T-24h (si T-24h est dans le futur)

**AC-NOT-027** — Rappel annulé
> GIVEN un rappel planifié pour l'intervention I
> WHEN l'événement INTERVENTION_ANNULEE pour I arrive
> THEN le rappel passe à statut ANNULE et ne sera pas déclenché

**AC-NOT-028** — Rappel expiré au redémarrage
> GIVEN un rappel dont le declencher_a est passé depuis plus de 60 min
> WHEN le service redémarre
> THEN le rappel passe à statut EXPIRE, aucune notification de rappel n'est envoyée

**AC-NOT-029** — Protection contre les envois multiples
> GIVEN deux instances du planificateur traitant le même rappel simultanément
> WHEN les deux tentent l'envoi
> THEN une seule notification de rappel est créée (optimistic locking sur version)

---

## Concurrence (RN-NOT-014)

**AC-NOT-030** — Lecture concurrente
> GIVEN deux requêtes PATCH /read sur la même notification NON_LUE arrivant simultanément
> WHEN les deux sont traitées
> THEN les deux retournent HTTP 200, la notification est LUE, dateLecture est cohérente (définie une seule fois)

---

## Confidentialité

**AC-NOT-031** — Contenu sans secret
> GIVEN toutes les notifications créées
> WHEN le contenu (titre_key + parametres_json) est inspecté
> THEN aucun pattern JWT, mot de passe ou token n'est présent

**AC-NOT-032** — Logs sans contenu de notification
> GIVEN une requête de lecture de notification
> WHEN les logs sont inspectés
> THEN seuls les identifiants UUID et les types d'événements apparaissent, jamais le titre ou le message

---

## Architecture hexagonale

**AC-NOT-033** — Indépendance du domaine
> GIVEN les classes du package `domain`
> WHEN analysées par ArchUnit
> THEN aucune dépendance vers Spring, JPA ou RabbitMQ n'existe

**AC-NOT-034** — Contrôleurs et repositories
> GIVEN les classes du package `presentation`
> WHEN analysées par ArchUnit
> THEN aucune dépendance directe vers les repositories JPA ni les entités JPA

---

## Seuils de couverture (non négociables)

| Périmètre | Seuil lignes |
|---|---:|
| `domain` | ≥ 90 % |
| `application` | ≥ 85 % |
| Global module | ≥ 80 % |
