# Matrice des permissions — Notification Service
# ARD AL KHAIR · Version 1.0 · Statut : PROPOSÉ — EN ATTENTE DE VALIDATION

---

## Principes appliqués

1. L'identité est toujours dérivée du `sub` Keycloak extrait du JWT. Aucun `userId` fourni par le client n'est accepté.
2. L'état du compte est vérifié à chaque appel protégé (cohérence avec Access Service).
3. Un compte BLOQUE ou DESACTIVE reçoit systématiquement 403, même avec un JWT techniquement valide.
4. Un administrateur accède uniquement à ses propres notifications en tant qu'utilisateur. Il n'a pas d'accès privilégié au contenu des notifications d'autres utilisateurs.
5. La réception des événements internes n'est pas exposée via l'API Gateway (`/internal/**` est denyAll).

---

## Matrice acteur / action / condition

| Action | AGRICULTEUR | CONSEILLER_AGRICOLE | ADMINISTRATEUR | Service interne authentifié | Condition |
|---|:---:|:---:|:---:|:---:|---|
| `GET /api/v1/notifications` | ✅ | ✅ | ✅ (ses propres) | ❌ | Compte ACTIF, seules ses notifications |
| `GET /api/v1/notifications/{id}` | ✅ | ✅ | ✅ (sien) | ❌ | Compte ACTIF, notification lui appartenant |
| `GET /api/v1/notifications/unread-count` | ✅ | ✅ | ✅ | ❌ | Compte ACTIF |
| `PATCH /api/v1/notifications/{id}/read` | ✅ | ✅ | ✅ | ❌ | Compte ACTIF, notification lui appartenant |
| `PATCH /api/v1/notifications/read-all` | ✅ | ✅ | ✅ | ❌ | Compte ACTIF, uniquement ses propres notifications |
| Réception événement RabbitMQ | ❌ | ❌ | ❌ | ✅ | Message valide d'un producteur autorisé |
| Consulter les métadonnées de livraison (interne) | ❌ | ❌ | ⚠️ À définir | ✅ | Endpoint interne non exposé via Gateway |
| Consulter les notifications d'un autre utilisateur | ❌ | ❌ | ❌ | ❌ | Interdit absolument |
| Créer une notification via REST | ❌ | ❌ | ❌ | ❌ | Interdit, création uniquement via événement |
| Supprimer une notification | ❌ | ❌ | ❌ | ❌ | Hors périmètre V1 |
| Modifier le contenu d'une notification | ❌ | ❌ | ❌ | ❌ | Immuable après création |

**Légende** : ✅ Autorisé · ❌ Refusé · ⚠️ À définir

---

## Vérification du statut du compte

Notification Service ne possède pas la source de vérité sur le statut des comptes. Deux stratégies sont possibles :

| Stratégie | Avantages | Inconvénients | Statut |
|---|---|---|---|
| Vérification synchrone via Access Service (REST interne) à chaque requête | Toujours cohérent | Couplage synchrone, latence, dépendance | Proposé comme approche V1 |
| Cache local à TTL court (ex : 60 s) avec invalidation sur événement | Performance | Fenêtre d'incohérence possible | Proposé pour optimisation |
| Lecture du claim JWT uniquement (sans vérification Access Service) | Simple, sans dépendance | Ne détecte pas la désactivation en cours de session | Insuffisant — interdit |

**Décision proposée** : Vérification synchrone Access Service V1, avec cache local 30 secondes maximum. À valider.

---

## Contrôles API Gateway

Conformément à `GatewaySecurity.java` :
- `/internal/**` → `denyAll()` (les endpoints internes de Notification Service ne transitent pas par Gateway)
- `/api/v1/**` → `authenticated()` (JWT Keycloak obligatoire)
- Tous les appels portent le Bearer token transmis par Gateway à Notification Service

---

## Routes à exposer dans AccessRoutes (ou NotificationRoutes)

Nouvelles routes à ajouter dans la Gateway :

```
GET  /api/v1/notifications              → notification-service
GET  /api/v1/notifications/{id}         → notification-service
GET  /api/v1/notifications/unread-count → notification-service
PATCH /api/v1/notifications/{id}/read   → notification-service
PATCH /api/v1/notifications/read-all    → notification-service
```

Les routes internes de Notification Service (dead-letter, monitoring, delivery status) **ne sont pas exposées via Gateway**.

---

## Client OAuth autorisé

Par cohérence avec Access Service, les routes Angular utilisent le client `ard-frontend`. Notification Service doit vérifier l'audience et le client autorisé de la même manière qu'Access Service.

Audience JWT proposée : `ard-notification-service` (à créer dans Keycloak — à valider).

---

## Droits métier distincts des permissions techniques

| Droit technique (Gateway) | Droit métier (Notification Service) |
|---|---|
| JWT valide émis par Keycloak | Compte ACTIF dans Access Service |
| Audience et client corrects | Notification appartient au sujet authentifié |
| Token non expiré | Aucune contrainte de priorité ou de rôle supplémentaire pour la consultation |
