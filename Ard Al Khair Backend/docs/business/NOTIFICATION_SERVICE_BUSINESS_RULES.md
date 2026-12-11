# Règles métier — Notification Service
# ARD AL KHAIR · Version 1.0 · Statut : PROPOSÉ — EN ATTENTE DE VALIDATION

---

## A. Création des notifications

### RN-NOT-001 — Origine autorisée
- **Intitulé** : Toute notification doit être créée par un événement métier interne authentifié.
- **Description** : Une notification ne peut être créée que via la réception d'un événement provenant d'un service producteur autorisé (Access, Parcel, Sensor, Disease, Irrigation). Aucune création directe n'est possible depuis le frontend ou par un appel REST anonyme.
- **Justification** : Préserver l'intégrité du canal de notification. Une création arbitraire permettrait l'injection de messages trompeurs.
- **Source** : AGENTS.md, ADR-007, diagramme de classes (Evenement → Notification).
- **Conditions d'application** : À chaque réception d'un message entrant dans la queue.
- **Comportement attendu** : Le service valide que le message provient d'un producteur connu avant de persister la notification.
- **Comportement interdit** : Créer une notification sans référence à un événement d'origine traçable.
- **Exemple** : Un event `ANALYSE_TERMINEE` de Disease Service déclenche la création d'une notification pour l'agriculteur propriétaire de la parcelle.
- **Critère d'acceptation** : GIVEN un message ne portant pas d'identifiant de service producteur valide WHEN le consommateur le traite THEN aucune notification n'est créée et le message est envoyé en dead-letter.
- **Statut** : Proposé

---

### RN-NOT-002 — Validation du contenu
- **Intitulé** : Chaque notification doit avoir un type, un titre, un message et un destinataire valides.
- **Description** : Le titre ne peut pas être vide. Le message ne peut pas être vide. Le type doit correspondre à une valeur connue de l'énumération `TypeNotification`. Le destinataire doit être un UUID de compte existant dans Access Service.
- **Justification** : Une notification sans contenu lisible ou sans destinataire identifiable ne peut pas être diffusée.
- **Source** : Diagramme de classes (Notification : id, titre, message, dateCreation, statut).
- **Comportement interdit** : Persister une notification avec titre null, message null ou destinataire inconnu.
- **Critère d'acceptation** : GIVEN un événement entrant avec titre absent WHEN le service tente de créer la notification THEN une erreur de validation est consignée et aucune notification n'est persistée.
- **Statut** : Proposé

---

### RN-NOT-003 — Identification du destinataire
- **Intitulé** : Le destinataire est déterminé côté serveur à partir des données de l'événement ; il n'est jamais fourni par l'utilisateur.
- **Description** : Pour un événement lié à une parcelle, le destinataire est l'agriculteur propriétaire de cette parcelle selon Parcel Service. Pour un événement nécessitant validation, le destinataire inclut le conseiller affecté. L'identifiant du destinataire n'est jamais lu depuis un paramètre de requête HTTP.
- **Justification** : Prévenir toute usurpation de destinataire. L'utilisateur ne choisit jamais pour qui une notification est créée.
- **Source** : identite-et-acces.md, ADR-005.
- **Comportement interdit** : Accepter un `recipientId` fourni directement par un client HTTP dans le corps de la requête.
- **Exemple** : L'événement `ANALYSE_TERMINEE` contient `parcelleId`. Le service récupère le propriétaire de cette parcelle via Parcel Service pour identifier le destinataire.
- **Critère d'acceptation** : GIVEN un appel REST avec un recipientId dans le corps WHEN le contrôleur traite la requête THEN 400 est retourné et aucune notification n'est créée.
- **Statut** : Proposé

---

### RN-NOT-004 — Horodatage UTC
- **Intitulé** : Toutes les dates sont stockées en UTC avec précision à la milliseconde.
- **Description** : `dateCreation`, `dateLecture` et toute date associée aux transitions utilisent `Instant` UTC. La timezone de l'utilisateur est une préoccupation de présentation, résolue côté client.
- **Source** : AGENTS.md (UTC), application.yml access-service (hibernate.jdbc.time_zone: UTC).
- **Comportement interdit** : Stocker une date sans timezone ou dans une timezone locale.
- **Critère d'acceptation** : GIVEN une notification créée WHEN on lit son `dateCreation` en base THEN la valeur est en UTC (timestamptz PostgreSQL).
- **Statut** : Confirmé (convention existante)

---

### RN-NOT-005 — Référence à l'événement d'origine
- **Intitulé** : Chaque notification conserve la référence à l'événement qui l'a déclenchée.
- **Description** : Le champ `sourceEvenementId` conserve l'identifiant de l'événement d'origine. Le champ `referenceObjet` conserve l'identifiant de la ressource métier concernée (parcelleId, analyseId, interventionId, capteurId selon le cas). Ces champs sont immuables après création.
- **Justification** : Traçabilité et déduplication. Permet de retrouver la notification liée à un événement donné.
- **Source** : Diagramme de classes (Evenement : type, dateCreation, referenceObjet → déclenche Notification).
- **Comportement interdit** : Modifier `sourceEvenementId` ou `referenceObjet` après création.
- **Critère d'acceptation** : GIVEN une notification créée depuis un événement E WHEN on consulte la notification THEN `sourceEvenementId` correspond à l'identifiant de E.
- **Statut** : Proposé

---

## B. Destinataires

### RN-NOT-006 — Isolation stricte entre utilisateurs
- **Intitulé** : Un utilisateur ne peut consulter que ses propres notifications.
- **Description** : Le `destinataireId` d'une notification est comparé à l'identité du sujet authentifié (issue du JWT, champ `sub` Keycloak). Aucun appel ne retourne des notifications d'un autre utilisateur.
- **Justification** : Confidentialité absolue. Les données de santé des cultures ou les décisions d'irrigation sont sensibles à l'échelle de l'exploitation.
- **Source** : identite-et-acces.md, ACCESS_SERVICE_PERMISSION_MATRIX.md.
- **Comportement interdit** : Retourner une notification dont le `destinataireId` ne correspond pas au `sub` du JWT présenté.
- **Critère d'acceptation** : GIVEN un JWT agriculteur A WHEN il appelle GET /api/v1/notifications THEN seules les notifications dont le destinataire est A sont retournées, même si d'autres notifications existent.
- **Statut** : Confirmé

---

### RN-NOT-007 — Respect des rôles pour la diffusion
- **Intitulé** : Les notifications de validation sont envoyées au conseiller agricole affecté, pas à tous les conseillers.
- **Description** : Pour un événement requérant validation (prédiction de maladie, décision d'irrigation), la notification est adressée au conseiller spécifiquement affecté à la parcelle concernée. En l'absence d'affectation active, la notification est créée mais sans destinataire conseiller (ou diffusée à un pool défini par configuration — à valider).
- **Justification** : Le diagramme UML et identite-et-acces.md précisent que le conseiller valide les prédictions et décisions pour les parcelles qui lui sont assignées.
- **Exceptions** : Si aucun conseiller n'est affecté, la stratégie de fallback est à définir. Proposition : notification en attente, sans destinataire conseiller, avec log d'alerte technique.
- **Critère d'acceptation** : GIVEN une prédiction de maladie sur la parcelle P-01 affectée au conseiller C1 WHEN l'événement arrive THEN une notification est créée pour C1 uniquement, pas pour C2.
- **Statut** : Proposé — stratégie de fallback à valider

---

### RN-NOT-008 — Comptes bloqués ou désactivés
- **Intitulé** : Un compte BLOQUE ou DESACTIVE ne reçoit pas de nouvelles notifications et ne peut pas consulter ses notifications existantes.
- **Description** : L'état du compte est vérifié à chaque appel REST protégé. Si le compte est BLOQUE ou DESACTIVE, le service retourne 403. Les notifications destinées à ce compte peuvent être créées mais leur consultation est bloquée tant que le compte n'est pas ACTIF. Les notifications ne sont pas supprimées lors du blocage.
- **Justification** : Cohérence avec la politique d'Access Service (StatutCompte). Un compte bloqué n'a pas accès aux ressources métier.
- **Source** : StatutCompte.java, identite-et-acces.md.
- **Comportement interdit** : Retourner des notifications à un compte dont le statut est BLOQUE ou DESACTIVE.
- **Critère d'acceptation** : GIVEN un JWT valide d'un compte BLOQUE WHEN GET /api/v1/notifications est appelé THEN 403 est retourné.
- **Statut** : Proposé

---

### RN-NOT-009 — Absence d'accès administratif global au contenu
- **Intitulé** : Un ADMINISTRATEUR n'accède pas au contenu des notifications des autres utilisateurs.
- **Description** : L'administrateur peut accéder à des métadonnées techniques de livraison (statut, tentatives, erreurs) via un endpoint interne non exposé à l'API Gateway, mais pas au titre ni au message des notifications d'autres utilisateurs.
- **Justification** : Respect de la vie privée. Les notifications contiennent des informations sur la santé des cultures et les décisions agronomiques.
- **Comportement interdit** : Exposer un endpoint `GET /api/v1/notifications?userId=X` accessible à l'administrateur retournant le contenu complet.
- **Critère d'acceptation** : GIVEN un JWT ADMINISTRATEUR WHEN GET /api/v1/notifications est appelé THEN seules ses propres notifications sont retournées (si l'administrateur en a).
- **Statut** : Proposé

---

## C. Cycle de vie

### RN-NOT-010 — État initial
- **Intitulé** : Toute notification est créée avec le statut NON_LUE.
- **Description** : Le statut initial d'une notification est `NON_LUE`. La `dateLecture` est null à la création. La date de création est l'instant UTC de la persistance.
- **Source** : Diagramme de classes (Notification : statut).
- **Comportement interdit** : Créer une notification avec statut LUE ou ARCHIVEE.
- **Critère d'acceptation** : GIVEN un événement métier valide reçu WHEN la notification est persistée THEN son statut est NON_LUE et sa dateLecture est null.
- **Statut** : Proposé

---

### RN-NOT-011 — Transitions autorisées
- **Intitulé** : Le seul cycle de vie supporté en V1 est NON_LUE → LUE. L'archivage est proposé pour V2.
- **Description** : Transitions V1 : `NON_LUE` → `LUE` (lecture individuelle ou collective). La transition inverse (LUE → NON_LUE) est interdite. L'archivage (`LUE` ou `NON_LUE` → `ARCHIVEE`) est hors périmètre V1 mais son statut est préservé dans le modèle de données pour éviter une migration future.
- **Comportement interdit** : Transition LUE → NON_LUE. Transition directe NON_LUE → ARCHIVEE en V1.
- **Critère d'acceptation** : GIVEN une notification LUE WHEN PATCH /api/v1/notifications/{id}/read est rappelé THEN 200 est retourné (idempotence) et la dateLecture n'est pas mise à jour.
- **Statut** : Proposé — archivage V2 à valider

---

### RN-NOT-012 — Date de lecture
- **Intitulé** : La `dateLecture` est renseignée à la première transition NON_LUE → LUE et ne change plus ensuite.
- **Description** : Lors de la première lecture, `dateLecture` prend la valeur de l'instant UTC courant. Les appels de lecture ultérieurs sur une notification déjà LUE ne modifient pas `dateLecture`.
- **Comportement interdit** : Mettre à jour `dateLecture` lors d'un appel sur une notification déjà LUE.
- **Critère d'acceptation** : GIVEN une notification NON_LUE WHEN PATCH /id/read est appelé THEN dateLecture est renseignée. WHEN PATCH /id/read est rappelé THEN dateLecture est identique à la première valeur.
- **Statut** : Proposé

---

### RN-NOT-013 — Lecture collective idempotente
- **Intitulé** : PATCH /read-all marque toutes les notifications NON_LUE du destinataire authentifié comme LUE, sans erreur si aucune n'existe.
- **Description** : L'opération est bornée au destinataire authentifié. Elle est idempotente : un second appel sans nouvelles notifications retourne 200 sans modification. Elle ne modifie pas les notifications déjà LUE.
- **Comportement interdit** : Modifier les notifications d'autres utilisateurs. Retourner 404 si aucune notification NON_LUE n'existe.
- **Critère d'acceptation** : GIVEN 5 notifications NON_LUE et 2 LUE WHEN PATCH /read-all THEN les 5 passent à LUE, les 2 existantes conservent leur dateLecture originale.
- **Statut** : Proposé

---

### RN-NOT-014 — Concurrence sur la lecture
- **Intitulé** : Deux requêtes simultanées de lecture sur la même notification produisent un résultat cohérent.
- **Description** : La transition NON_LUE → LUE est protégée par optimistic locking (colonne `version`). En cas de conflit, une des deux requêtes réussit et l'autre retente ou retourne 200 (car la notification est déjà LUE, ce qui satisfait l'objectif).
- **Justification** : Un utilisateur peut ouvrir plusieurs onglets ou avoir plusieurs sessions parallèles.
- **Comportement attendu** : Pas de duplication de `dateLecture`, pas d'exception non gérée. Les deux requêtes retournent 200.
- **Statut** : Proposé

---

## D. Priorité et classification

### RN-NOT-015 — Types de notification métier
- **Intitulé** : Chaque notification appartient à l'un des types définis dans `TypeNotification`.
- **Description** : Types V1 (issus du diagramme de classes) : `DIAGNOSTIC`, `IRRIGATION`, `METEO`, `CAPTEUR`, `INTERVENTION`. Ces types sont utilisés pour le filtrage côté Angular.
- **Source** : Diagramme de classes (énumération TypeNotification : DIAGNOSTIC, IRRIGATION, METEO, CAPTEUR, INTERVENTION).
- **Comportement interdit** : Créer une notification avec un type absent de l'énumération.
- **Critère d'acceptation** : GIVEN un filtre `type=DIAGNOSTIC` WHEN GET /api/v1/notifications?type=DIAGNOSTIC THEN seules les notifications de type DIAGNOSTIC sont retournées.
- **Statut** : Confirmé (issu du diagramme UML)

---

### RN-NOT-016 — Niveaux de priorité
- **Intitulé** : Chaque notification possède un niveau de priorité parmi INFO, AVERTISSEMENT, CRITIQUE.
- **Description** : Le niveau est déterminé par le service producteur dans son événement, pas par Notification Service. Notification Service n'interprète pas les valeurs agronomiques pour en déduire une priorité.
- **Justification** : Chaque service producteur est seul responsable de l'évaluation de la gravité de ses propres événements. Notification Service ne recalcule pas de seuil agronomique.
- **Comportement interdit** : Modifier le niveau de priorité d'une notification après sa création. Calculer la priorité à partir des valeurs de mesure ou de pourcentage de confiance au sein de Notification Service.
- **Critère d'acceptation** : GIVEN un événement avec `priorite=CRITIQUE` WHEN la notification est créée THEN son niveau de priorité est CRITIQUE.
- **Statut** : Proposé

---

### RN-NOT-017 — Validation obligatoire du conseiller
- **Intitulé** : Notification Service ne prend aucune décision de validation à la place du conseiller.
- **Description** : Pour les événements HYPOTHESE_A_CONFIRMER (maladie) ou EN_ATTENTE (irrigation), Notification Service crée une notification informant le conseiller qu'une validation est requise. Il ne déclenche pas lui-même la validation, ne modifie pas le statut de l'analyse ou de la décision d'irrigation, et ne substitue aucune action automatique à la décision humaine.
- **Source** : Diagramme cas d'utilisation (note : « La prédiction est une hypothèse. La validation du conseiller est obligatoire. »), identite-et-acces.md.
- **Comportement interdit** : Modifier l'état d'une Analyse ou d'une DemandeIrrigation. Envoyer une notification de confirmation sans action humaine préalable.
- **Critère d'acceptation** : GIVEN un événement HYPOTHESE_A_CONFIRMER WHEN la notification est créée pour le conseiller THEN l'état de l'analyse dans Disease Service reste inchangé.
- **Statut** : Confirmé

---

## E. Déduplication

### RN-NOT-018 — Idempotence par clé de déduplication
- **Intitulé** : Un même événement reçu deux fois ne crée qu'une seule notification.
- **Description** : Chaque événement entrant porte une `cléIdempotence` (combinaison : `serviceProducteur + typeEvenement + referenceObjet + versionEvenement`). Avant création, le service vérifie l'existence d'une entrée dans l'`inbox_evenement` avec cette clé. Si elle existe avec statut TRAITE, le message est acquitté sans créer de doublon.
- **Justification** : RabbitMQ garantit la livraison au moins une fois (at-least-once). La déduplication est obligatoire côté consommateur.
- **Source** : ADR-007 (idempotence pour les flux futurs), V8__access_outbox.sql (modèle de référence).
- **Comportement interdit** : Créer deux notifications identiques pour le même événement.
- **Exemple** : Si Disease Service publie `ANALYSE_TERMINEE` avec `analyseId=X` deux fois (retry réseau), Notification Service crée la notification la première fois et l'acquitte silencieusement la deuxième.
- **Critère d'acceptation** : GIVEN un événement E reçu deux fois avec la même cléIdempotence WHEN le second est traité THEN aucune nouvelle notification n'est créée.
- **Statut** : Proposé

---

### RN-NOT-019 — Réémission légitime vs doublon technique
- **Intitulé** : Un événement portant une version différente pour la même ressource est un nouvel événement métier, pas un doublon.
- **Description** : Si Disease Service réémet un événement pour la même analyse avec un numéro de version incrémenté (ex : correction de la prédiction), c'est un nouvel événement légitime. La clé de déduplication inclut la version pour permettre cette distinction.
- **Comportement attendu** : Deux versions d'un même événement génèrent deux notifications distinctes si leur `cléIdempotence` diffère.
- **Critère d'acceptation** : GIVEN deux événements pour analyseId=X avec version=1 et version=2 WHEN les deux sont traités THEN deux notifications distinctes sont créées.
- **Statut** : Proposé

---

## F. Rappels

### RN-NOT-020 — Rappel avant intervention d'irrigation
- **Intitulé** : Un rappel est envoyé à l'agriculteur avant la date prévue d'une intervention d'irrigation planifiée.
- **Description** : Lorsqu'une Intervention de type PLANIFIEE est créée, Notification Service planifie un rappel `DELAI_RAPPEL_HEURES` avant `datePrevue` (proposition : 24 h, à valider). Le rappel est de type `INTERVENTION`, priorité `AVERTISSEMENT`.
- **Justification** : Diagramme de cas d'utilisation (Planifier l'irrigation → Enregistrer l'intervention). Le rappel améliore la réactivité de l'agriculteur.
- **Conditions d'application** : Uniquement si la `datePrevue` est dans le futur au moment de la planification du rappel.
- **Exceptions** : Si l'intervention est ANNULEE avant le déclenchement du rappel, le rappel est annulé.
- **Comportement interdit** : Envoyer un rappel pour une intervention déjà ANNULEE ou REALISEE.
- **Critère d'acceptation** : GIVEN une intervention planifiée pour T WHEN l'événement arrive THEN un rappel est planifié pour T-24h (si T-24h est dans le futur). WHEN l'intervention est annulée THEN le rappel est supprimé ou marqué ANNULE.
- **Statut** : Proposé — délai exact à valider

---

### RN-NOT-021 — Prévention des rappels obsolètes après redémarrage
- **Intitulé** : Au redémarrage, les rappels dont la date de déclenchement est passée ne sont pas envoyés en masse.
- **Description** : Si le service redémarre après une interruption, les rappels dont le `declencherA` est dans le passé sont traités comme expirés. Une notification de type « rappel manqué » peut être émise selon une politique configurable (à valider), mais aucune notification tardive d'irrigation n'est envoyée si l'intervention est déjà REALISEE ou ANNULEE.
- **Comportement interdit** : Envoyer un rappel dont la date de déclenchement est passée depuis plus de RAPPEL_EXPIRATION_MINUTES (proposition : 60 min, à valider).
- **Critère d'acceptation** : GIVEN un rappel planifié dont la date est passée depuis plus de 60 min WHEN le service redémarre THEN le rappel n'est pas envoyé.
- **Statut** : Proposé — politique à valider

---

### RN-NOT-022 — Protection contre les envois multiples de rappels
- **Intitulé** : Un rappel ne peut être envoyé qu'une seule fois, même en cas d'exécution concurrente du planificateur.
- **Description** : Le déclenchement d'un rappel est protégé par une mise à jour atomique du statut (`PENDING` → `PROCESSING`) avant l'envoi. Si deux instances du service tentent de déclencher le même rappel, une seule réussit la mise à jour et procède à l'envoi.
- **Justification** : Le service peut être déployé en plusieurs instances. Le planificateur peut être exécuté en parallèle.
- **Critère d'acceptation** : GIVEN deux instances du service planifiant le même rappel simultanément WHEN les deux tentent l'envoi THEN un seul rappel est effectivement envoyé.
- **Statut** : Proposé

---

## G. Confidentialité

### RN-NOT-023 — Contenu minimal
- **Intitulé** : Le message d'une notification ne contient jamais de mot de passe, token, secret ou donnée sensible d'authentification.
- **Description** : Les notifications contiennent uniquement des informations agricoles (nom de parcelle, type de culture, résultat d'analyse, niveau d'humidité résumé). Elles ne reproduisent jamais un JWT, un code de vérification email, un mot de passe temporaire ou tout secret d'authentification.
- **Source** : steering/security.md.
- **Comportement interdit** : Inclure un JWT, un refresh token, un code OTP ou un mot de passe dans le champ `message`.
- **Critère d'acceptation** : GIVEN le contenu d'une notification WHEN inspecté THEN aucun pattern JWT (3 segments base64 séparés par des points) ni mot de passe n'est présent.
- **Statut** : Confirmé

---

### RN-NOT-024 — Absence de fuite entre exploitations
- **Intitulé** : Le contenu d'une notification ne révèle jamais d'information sur les parcelles ou exploitations d'un autre utilisateur.
- **Description** : Le champ `referenceObjet` pointe vers une ressource appartenant au destinataire. Le message ne cite que les ressources propres au destinataire.
- **Comportement interdit** : Un message de notification mentionnant l'identifiant ou le nom d'une parcelle appartenant à un tiers.
- **Statut** : Confirmé

---

### RN-NOT-025 — Journalisation sécurisée
- **Intitulé** : Les logs ne contiennent jamais le contenu complet d'une notification ni les informations personnelles du destinataire.
- **Description** : Les logs utilisent uniquement les identifiants techniques (UUID de notification, UUID de destinataire, type d'événement). Le titre et le message d'une notification ne sont jamais loggés.
- **Source** : steering/security.md.
- **Statut** : Confirmé

---

## H. Internationalisation

### RN-NOT-026 — Clés de traduction
- **Intitulé** : Le titre et le message d'une notification sont stockés sous forme de clé de traduction et de paramètres métier, pas sous forme de texte libre.
- **Description** : Le champ `titreKey` contient une clé (ex : `notification.diagnostic.analyse_terminee.titre`). Le champ `messageKey` contient une clé (ex : `notification.diagnostic.analyse_terminee.message`). Le champ `parametresJson` contient les paramètres de substitution (nom de parcelle, type de culture, score de confiance). La résolution en texte lisible est faite côté client (Angular) ou par le service selon le canal de diffusion.
- **Justification** : Trois langues sont supportées (fr, ar, en). Le frontend Angular gère déjà fr.json, ar.json, en.json. Les locales font partie de l'architecture existante.
- **Source** : Fichiers fr.json, ar.json, en.json du frontend Angular. Navigation et labels multilingues déjà présents.
- **Comportement interdit** : Stocker un texte libre en français directement dans la colonne `titre` ou `message`.
- **Critère d'acceptation** : GIVEN une notification créée WHEN le champ titreKey est lu THEN il contient une clé de traduction commençant par `notification.`.
- **Statut** : Proposé — catalogue de clés à définir lors de l'implémentation

---

### RN-NOT-027 — Langue par défaut et traduction manquante
- **Intitulé** : En l'absence de traduction pour la langue demandée, le service retourne la version française.
- **Description** : Si le paramètre `lang=ar` est présent mais que la clé n'existe pas en arabe, la valeur française est retournée avec un indicateur `translationFallback: true`.
- **Comportement interdit** : Retourner une clé brute non résolue au lieu d'un texte lisible.
- **Statut** : Proposé

---

## I. Conservation

### RN-NOT-028 — Durée de conservation
- **Intitulé** : Les notifications sont conservées au minimum 90 jours (proposition à valider).
- **Description** : Les notifications LUE de plus de 90 jours peuvent être archivées ou supprimées selon la politique définie. Les notifications NON_LUE ne sont jamais supprimées automatiquement. La durée exacte est à valider avec les exigences métier et légales.
- **Justification** : Un agriculteur peut ne pas consulter l'application pendant plusieurs semaines (période de récolte). 90 jours est une proposition conservatrice.
- **Comportement interdit** : Supprimer automatiquement une notification NON_LUE.
- **Statut** : Proposé — durée à valider

---

### RN-NOT-029 — Distinction notification et journal d'audit
- **Intitulé** : La table des notifications n'est pas un journal d'audit technique.
- **Description** : Le journal d'audit technique (qui a fait quoi, quand, sur quelle ressource) est distinct de la table des notifications utilisateur. Les notifications sont destinées à l'utilisateur final. Les audits sont destinés aux opérations et à la conformité.
- **Justification** : Access Service dispose déjà de `access_account_audit`. Notification Service ne doit pas dupliquer ce rôle.
- **Comportement interdit** : Utiliser la table `notification` pour consigner des actions techniques d'administration ou de sécurité.
- **Statut** : Confirmé
