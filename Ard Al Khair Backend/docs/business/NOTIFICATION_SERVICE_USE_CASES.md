# Cas d'utilisation — Notification Service
# ARD AL KHAIR · Version 1.0 · Statut : PROPOSÉ — EN ATTENTE DE VALIDATION

---

## Référence UML

**Source** : `docs/uml/cas-utilisation-global-final.png`

Le domaine Suivi contient le cas d'utilisation « Consulter les notifications et les rapports », accessible à l'Agriculteur et au Conseiller agricole. Ce cas est le seul cas d'utilisation directement visible dans le diagramme global lié aux notifications. Tous les cas décrits ci-dessous en sont la décomposition fonctionnelle ou découlent des événements produits par les autres domaines.

---

## UC-NOT-001 — Consulter ses notifications

- **Acteurs** : Agriculteur, Conseiller agricole
- **Source UML** : « Consulter les notifications et les rapports » (domaine Suivi)
- **Objectif** : Permettre à l'utilisateur authentifié de consulter la liste paginée de ses notifications avec filtrage par type, priorité et statut de lecture.
- **Authentification** : JWT Bearer valide (client `ard-frontend`)
- **Autorisation** : Compte ACTIF. Seules les notifications du sujet authentifié sont retournées.
- **Préconditions** : L'utilisateur est authentifié avec un JWT valide. Son compte est ACTIF dans Access Service.
- **Scénario nominal** :
  1. L'utilisateur ouvre la section notifications dans l'interface Angular.
  2. Angular appelle `GET /api/v1/notifications` avec le Bearer token.
  3. Notification Service extrait le `sub` du JWT, identifie le compte correspondant.
  4. Le service interroge la base de données avec filtres optionnels (type, priorité, statut lu/non lu).
  5. Une page de notifications est retournée (tri par `dateCreation` DESC, pagination).
  6. Angular affiche la liste avec le compteur de non lues.
- **Scénarios alternatifs** :
  - Aucune notification existante : retourner page vide (200, contenu vide) sans 404.
  - Filtres invalides (type inconnu) : 400 avec Problem Details.
- **Exceptions** :
  - JWT absent ou invalide : 401
  - Compte BLOQUE ou DESACTIVE : 403
  - Service indisponible : 503
- **Postconditions** : La liste est retournée. Aucune modification de statut n'est effectuée.
- **Critères d'acceptation** :
  - GIVEN un agriculteur ACTIF avec 5 notifications WHEN GET /api/v1/notifications THEN 200, liste de 5 notifications
  - GIVEN un agriculteur BLOQUE WHEN GET /api/v1/notifications THEN 403
  - GIVEN un filtre type=DIAGNOSTIC WHEN GET /api/v1/notifications?type=DIAGNOSTIC THEN seules les DIAGNOSTIC sont retournées
- **Statut** : Confirmé (issu UML)

---

## UC-NOT-002 — Consulter une notification par identifiant

- **Acteurs** : Agriculteur, Conseiller agricole
- **Objectif** : Afficher le détail complet d'une notification spécifique.
- **Préconditions** : L'utilisateur est authentifié. La notification appartient à l'utilisateur authentifié.
- **Scénario nominal** :
  1. L'utilisateur clique sur une notification dans la liste.
  2. Angular appelle `GET /api/v1/notifications/{id}`.
  3. Notification Service vérifie que la notification appartient au sujet authentifié.
  4. La notification est retournée avec son contenu complet.
- **Exceptions** :
  - Notification appartenant à un autre utilisateur : 403 (ne pas utiliser 404 pour éviter l'énumération)
  - Notification inexistante : 404
- **Critères d'acceptation** :
  - GIVEN notification N appartenant à A WHEN A appelle GET /notifications/N THEN 200 et contenu complet
  - GIVEN notification N appartenant à A WHEN B appelle GET /notifications/N THEN 403
- **Statut** : Proposé

---

## UC-NOT-003 — Consulter le compteur de notifications non lues

- **Acteurs** : Agriculteur, Conseiller agricole
- **Objectif** : Alimenter le badge (cloche) de l'en-tête Angular avec le nombre de notifications NON_LUE.
- **Source Angular** : header.component.html — `<b class="notice-count">{{ui.noticeCount}}</b>` actuellement avec donnée statique « 3 ».
- **Préconditions** : L'utilisateur est authentifié.
- **Scénario nominal** :
  1. Angular charge l'en-tête et appelle `GET /api/v1/notifications/unread-count`.
  2. Notification Service retourne le compte des notifications NON_LUE du sujet authentifié.
  3. Angular met à jour le badge.
- **Performance** : Cet endpoint doit être optimisé (requête COUNT indexée). Il est appelé fréquemment.
- **Critères d'acceptation** :
  - GIVEN 3 notifications NON_LUE et 2 LUE WHEN GET /unread-count THEN `{"count": 3}`
  - GIVEN 0 notification NON_LUE WHEN GET /unread-count THEN `{"count": 0}` (pas de 404)
- **Statut** : Confirmé (interface Angular existante)

---

## UC-NOT-004 — Marquer une notification comme lue

- **Acteurs** : Agriculteur, Conseiller agricole
- **Objectif** : Enregistrer la lecture d'une notification spécifique.
- **Préconditions** : La notification appartient à l'utilisateur authentifié. Son statut est NON_LUE (ou déjà LUE pour l'idempotence).
- **Scénario nominal** :
  1. L'utilisateur ouvre une notification.
  2. Angular appelle `PATCH /api/v1/notifications/{id}/read`.
  3. Notification Service vérifie l'appartenance, passe le statut à LUE, renseigne `dateLecture` si NON_LUE.
  4. 200 est retourné.
- **Idempotence** : Si la notification est déjà LUE, 200 est retourné sans modification.
- **Critères d'acceptation** :
  - GIVEN notification NON_LUE WHEN PATCH /id/read THEN statut=LUE, dateLecture renseignée
  - GIVEN notification LUE WHEN PATCH /id/read THEN 200, dateLecture inchangée
  - GIVEN notification d'un autre utilisateur WHEN PATCH /id/read THEN 403
- **Statut** : Confirmé (interface Angular avec cloche de notifications)

---

## UC-NOT-005 — Marquer toutes les notifications comme lues

- **Acteurs** : Agriculteur, Conseiller agricole
- **Objectif** : Marquer d'un coup toutes les notifications NON_LUE du destinataire comme LUE.
- **Scénario nominal** :
  1. L'utilisateur clique « Tout marquer comme lu » dans l'interface.
  2. Angular appelle `PATCH /api/v1/notifications/read-all`.
  3. Notification Service met à jour toutes les notifications NON_LUE du sujet authentifié.
  4. 200 est retourné avec le nombre de notifications mises à jour.
- **Idempotence** : Si aucune notification NON_LUE n'existe, retourner 200 avec `{"updated": 0}`.
- **Critères d'acceptation** :
  - GIVEN 5 notifications NON_LUE WHEN PATCH /read-all THEN 5 passent à LUE, `{"updated": 5}`
  - GIVEN 0 notification NON_LUE WHEN PATCH /read-all THEN 200, `{"updated": 0}`
- **Statut** : Proposé

---

## UC-NOT-006 — Recevoir et traiter un événement métier (interne)

- **Acteurs** : Service producteur authentifié (Disease, Irrigation, Sensor, Access)
- **Objectif** : Consommer un événement RabbitMQ, créer la notification correspondante, en garantissant l'idempotence.
- **Préconditions** : L'événement est valide, signé par un producteur authentifié, et porte une `cléIdempotence`.
- **Scénario nominal** :
  1. Un message arrive dans la queue de Notification Service.
  2. Le consommateur vérifie si la `cléIdempotence` existe déjà dans `inbox_evenement`.
  3. Si inconnue, le consommateur persiste l'entrée inbox (statut TRAITEMENT_EN_COURS) et la notification dans la même transaction.
  4. L'entrée inbox passe à TRAITE.
  5. Le message est acquitté (ack).
- **Scénario alternatif — doublon** :
  1. La `cléIdempotence` existe avec statut TRAITE.
  2. Le message est acquitté sans créer de notification (idempotence).
- **Exception — message invalide** :
  1. Le message ne peut pas être désérialisé ou manque de champs obligatoires.
  2. Il est rejeté en dead-letter après N tentatives (N configurable, proposition : 3).
- **Critères d'acceptation** :
  - GIVEN un événement valide inconnu WHEN consommé THEN notification créée, inbox TRAITE, message acquitté
  - GIVEN un événement avec cléIdempotence déjà TRAITE WHEN reçu THEN aucune notification créée, acquitté
  - GIVEN un message malformé WHEN reçu THEN N tentatives puis dead-letter, alerte technique
- **Statut** : Proposé

---

## Scénarios bout en bout

### Scénario 1 — Maladie détectée, en attente de validation

1. **Disease Service** publie `ANALYSE_PHOTO_TERMINEE` avec `etatAnalyse=HYPOTHESE_A_CONFIRMER` pour la parcelle P-03.
2. **Notification Service** consomme l'événement, vérifie l'idempotence.
3. Il identifie l'agriculteur propriétaire de P-03 via Parcel Service (appel REST interne).
4. Il identifie le conseiller affecté à P-03 (via Parcel Service ou Access Service — à préciser).
5. Deux notifications sont créées : une pour l'agriculteur (INFO : « Diagnostic disponible ») et une pour le conseiller (AVERTISSEMENT : « Prédiction à valider »).
6. L'Angular de l'agriculteur met à jour le compteur (+1). Le badge passe à 1.
7. Le conseiller se connecte, voit sa notification de validation, navigue vers l'analyse.

---

### Scénario 2 — Prédiction validée par le conseiller

1. Le conseiller valide la prédiction dans Disease Service.
2. **Disease Service** publie `PREDICTION_VALIDEE` avec le code maladie.
3. **Notification Service** crée une notification CRITIQUE pour l'agriculteur : « Maladie confirmée : Tache foliaire ».
4. Le compteur de l'agriculteur augmente. L'agriculteur est informé du traitement recommandé.

---

### Scénario 3 — Photo inexploitable

1. Le conseiller rejette la photo (DecisionAvis = PHOTO_INEXPLOITABLE).
2. **Disease Service** publie `NOUVELLE_PHOTO_REQUISE`.
3. **Notification Service** crée une notification AVERTISSEMENT pour l'agriculteur : « Nouvelle photo requise pour P-03 ».
4. L'action proposée redirige vers la page de soumission de photo.

---

### Scénario 4 — Recommandation d'irrigation à valider

1. **Irrigation Service** calcule une décision OUI pour la parcelle P-01 (DemandeIrrigation, EtatDemandeIrrigation=EN_ATTENTE).
2. **Notification Service** crée une notification AVERTISSEMENT pour l'agriculteur (« Recommandation d'irrigation disponible ») et une pour le conseiller (« Décision à valider »).
3. Le conseiller valide. **Irrigation Service** publie `DECISION_IRRIGATION_CALCULEE` avec validation implicite.
4. Résultat : l'agriculteur reçoit confirmation que l'irrigation peut être planifiée.

---

### Scénario 5 — Irrigation planifiée avec rappel

1. **Irrigation Service** publie `INTERVENTION_PLANIFIEE` pour datePrevue = 15 décembre 2026.
2. **Notification Service** crée une notification INFO pour l'agriculteur et planifie un rappel pour le 14 décembre 2026 à la même heure.
3. Le 14 décembre, le planificateur déclenche la notification de rappel de type INTERVENTION, priorité AVERTISSEMENT.

---

### Scénario 6 — Irrigation annulée avant le rappel

1. **Irrigation Service** publie `INTERVENTION_ANNULEE` pour l'intervention prévue le 15 décembre.
2. **Notification Service** crée une notification INFO pour l'agriculteur (« Irrigation annulée »).
3. Il localise le rappel planifié pour cette intervention et le marque ANNULE.
4. Le 14 décembre, le planificateur ignore le rappel ANNULE.

---

### Scénario 7 — Mesure de capteur anormale

1. **Sensor Service** détecte que l'humidité du sol du capteur CAP-002 (parcelle P-02) dépasse un seuil bas.
2. Il publie `MESURE_ANORMALE`.
3. **Notification Service** crée une notification AVERTISSEMENT pour l'agriculteur propriétaire de P-02 : « Humidité anormale détectée — CAP-002 ».
4. L'action proposée redirige vers /capteurs/{capteurId}/measurements.

---

### Scénario 8 — Événement reçu deux fois (doublon réseau)

1. **Disease Service** publie `ANALYSE_PHOTO_TERMINEE` pour analyseId=UUID-123.
2. Le réseau réachemine le message une deuxième fois (at-least-once delivery RabbitMQ).
3. **Notification Service** reçoit le premier message, crée la notification, marque l'inbox TRAITE.
4. Le second message arrive. La cléIdempotence est connue avec statut TRAITE.
5. Aucune nouvelle notification n'est créée. Le message est acquitté silencieusement.
6. L'agriculteur ne reçoit qu'une seule notification.

---

### Scénario 9 — Utilisateur consultant les notifications d'un autre (tentative)

1. L'agriculteur A tente d'accéder à `GET /api/v1/notifications/{id}` avec l'identifiant d'une notification appartenant à l'agriculteur B.
2. Notification Service extrait le `sub` du JWT (sub de A).
3. Il vérifie que `destinataireId` de la notification est différent de sub de A.
4. Il retourne **403** (pas 404, pour ne pas révéler l'existence de la notification).

---

### Scénario 10 — Compte désactivé avec JWT encore valide

1. L'administrateur désactive le compte de l'agriculteur A dans Access Service.
2. A possède un JWT valide émis il y a 2 minutes (durée 5 min).
3. A appelle `GET /api/v1/notifications`.
4. Notification Service vérifie le statut du compte via Access Service (ou via un cache court).
5. Le statut est DESACTIVE → 403.
6. A ne peut pas consulter ses notifications tant que son compte n'est pas réactivé.

---

### Scénario 11 — Deux requêtes simultanées de lecture

1. L'agriculteur A ouvre deux onglets. Les deux envoient simultanément `PATCH /api/v1/notifications/{id}/read`.
2. La première requête acquiert le verrou optimiste, passe le statut à LUE, renseigne dateLecture, retourne 200.
3. La deuxième requête tente la mise à jour. La notification est déjà LUE.
4. Elle retourne 200 (idempotence) sans modifier dateLecture.
5. Le compteur de non lues est cohérent dans les deux onglets.

---

### Scénario 12 — Indisponibilité temporaire de Parcel Service

1. `ANALYSE_PHOTO_TERMINEE` arrive dans la queue.
2. Notification Service tente de récupérer le propriétaire de la parcelle via Parcel Service.
3. Parcel Service est temporairement indisponible (timeout).
4. Notification Service ne crée pas la notification immédiatement.
5. Le message RabbitMQ est nacké (nack) et replanifié selon la politique de retry.
6. Après rétablissement de Parcel Service, le message est retraité avec succès.
7. Après N tentatives infructueuses, le message est envoyé en dead-letter et une alerte technique est émise.
