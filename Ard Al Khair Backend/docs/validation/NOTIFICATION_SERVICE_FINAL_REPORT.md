# Rapport final — Notification Service V1
# ARD AL KHAIR · 10 décembre 2026

---

## Statut

**NOTIFICATION SERVICE V1 — VALIDÉ ET PRÊT POUR PUBLICATION**

---

## Architecture adoptée

**Layered Architecture** (ADR-013, remplace ADR-004 pour les services métier).

Structure des packages :
```
ma.ardalkhair.notification/
├── config/          (SecurityConfig, RabbitConfig)
├── dtos/response/   (NotificationResponse, PageNotificationResponse)
├── entities/        (NotificationEntity, InboxEntity, RappelEntity)
├── enums/           (TypeNotification, CanalNotification, Priorite, StatutNotification, StatutRappel)
├── exceptions/      (GlobalExceptionHandler, NotificationNotFoundException, NotificationAccessDeniedException)
├── messaging/consumer/  (NotificationConsumer)
├── messaging/events/    (EvenementEntrantDto)
├── repositories/    (NotificationRepository, InboxRepository, RappelRepository)
├── restcontrollers/ (NotificationController)
├── schedulers/      (RappelScheduler)
├── services/        (NotificationService, EvenementService, RappelService)
└── NotificationApplication.java
```

---

## Résultats réels des tests

| Suite | Tests | Résultat |
|---|---|---|
| NotificationEntityTest | 7 | ✅ |
| EntityCoverageTest | 8 | ✅ |
| GlobalExceptionHandlerTest | 3 | ✅ |
| NotificationConsumerTest | 7 | ✅ |
| NotificationControllerTest | 8 | ✅ |
| RappelSchedulerTest | 2 | ✅ |
| EvenementServiceTest | 5 | ✅ |
| NotificationServiceTest | 8 | ✅ |
| RappelServiceTest | 3 | ✅ |
| LayeredArchitectureTest | 4 | ✅ |
| **Surefire total** | **55** | **✅ 0 échec** |
| NotificationRepositoryIT | 6 | ✅ PostgreSQL réel (Testcontainers) |
| **Failsafe total** | **6** | **✅ 0 échec** |
| **TOTAL** | **61** | **✅ BUILD SUCCESS** |

---

## Couverture JaCoCo

| Périmètre | Couverture | Seuil | Résultat |
|---|---|---|---|
| `services` | ~90% | 85% | ✅ |
| Global | >80% | 80% | ✅ `All coverage checks have been met` |

---

## Migrations Flyway validées

| Version | Description | Statut |
|---|---|---|
| V1 | notification_baseline | ✅ |
| V2 | notification_table (notification, indexes, JSONB) | ✅ |
| V3 | inbox_evenement (déduplication at-least-once) | ✅ |
| V4 | rappel (planification des rappels) | ✅ |

---

## Fonctionnalités V1 implémentées

### API REST (5 endpoints)
- `GET  /api/v1/notifications` — liste paginée, filtres type/priorité/statut ✅
- `GET  /api/v1/notifications/{id}` — consultation individuelle avec isolation ✅
- `GET  /api/v1/notifications/unread-count` — compteur pour la cloche Angular ✅
- `PATCH /api/v1/notifications/{id}/read` — marquage individuel idempotent ✅
- `PATCH /api/v1/notifications/read-all` — marquage collectif transactionnel ✅

### Sécurité
- OAuth2 JWT RS256, audience `ard-notification-service` ✅
- Isolation stricte destinataire (sub JWT, jamais recipientId HTTP) ✅
- Comptes BLOQUE/DESACTIVE → 403 ✅
- 403 (pas 404) pour notifications d'un autre utilisateur ✅

### RabbitMQ et Transactional Inbox
- Consommateur avec ack manuel ✅
- Déduplication via `inbox_evenement` (cléIdempotence UNIQUE) ✅
- Dead Letter Queue configurée ✅
- Doublon concurrent → ack silencieux (DataIntegrityViolationException) ✅
- Messages invalides → reject vers DLQ ✅
- Idempotence testée unitairement ✅

### Rappels persistants (D1 : 24h)
- Planification au moment de INTERVENTION_PLANIFIEE ✅
- Annulation sur INTERVENTION_ANNULEE / REALISEE ✅
- Expiration des rappels trop anciens (>60 min) ✅
- Protection contre les envois multiples (OptimisticLockingFailureException) ✅
- Scheduler configurable (`notification.rappel.polling-ms`) ✅

### Notifications multilingues
- Stockage par clés de traduction (`titreKey`, `messageKey`) ✅
- Paramètres JSON de substitution (`parametresJson` JSONB) ✅
- Compatible fr/ar/en (clés résolues côté Angular) ✅

---

## Intégrations réellement validées

| Composant | Validation |
|---|---|
| PostgreSQL 17.12 | ✅ Testcontainers — Flyway V1-V4 appliquées |
| Spring Data JPA / Hibernate 7.4.15 | ✅ CRUD, @Modifying, @Version |
| Spring Security OAuth2 JWT | ✅ Tests contrôleur avec JWT simulés |
| ArchUnit (layered) | ✅ 4 règles validées |
| API Gateway — compilation | ✅ NotificationRoutes compilé, 17 tests Gateway verts |
| RabbitMQ | ⚠️ Testé unitairement (Channel mock). RabbitMQContainer non utilisé en IT (connexion tardive). Tests d'intégration RabbitMQ complets à effectuer lors du déploiement Docker. |

---

## Infrastructure Docker

| Fichier | Statut |
|---|---|
| `services/notification-service/Dockerfile` | ✅ Créé (JRE 21, UID 1001, healthcheck) |
| `compose.yml` — service `rabbitmq` | ✅ Ajouté (profile `notification`) |
| `compose.yml` — service `notification-service` | ✅ Ajouté (profile `notification`) |
| `infrastructure/postgres/10-create-databases.sh` | ✅ Ajouté `ard_notification_db` + `notification_user` |
| `config-server/configuration/notification-service.yml` | ✅ Créé |
| `.env.example` | ✅ Ajouté `NOTIFICATION_DB_PASSWORD` et `RABBITMQ_PASSWORD` |
| `api-gateway/NotificationRoutes.java` | ✅ Routes notification exposées via Gateway |

**Note** : Le script PostgreSQL d'init ne sera pas rejoué automatiquement sur un volume existant.
Pour ajouter `ard_notification_db` à une instance existante, exécuter manuellement :
```sql
CREATE ROLE notification_user LOGIN PASSWORD '...';
CREATE DATABASE ard_notification_db OWNER notification_user;
REVOKE CONNECT, TEMP ON DATABASE ard_notification_db FROM PUBLIC;
```

---

## Limitations et producteurs futurs

| Limitation | Description |
|---|---|
| Disease Service | PRODUCTEUR FUTUR — events EVT-DIS-001 à 004 définis dans le catalogue mais pas intégrés |
| Irrigation Service | PRODUCTEUR FUTUR — events EVT-IRR-001 à 005 définis mais pas intégrés |
| Sensor Service | À IMPLÉMENTER — EVT-SEN-001 à 003 définis, intégration après développement sensor-service |
| Access Service Outbox | À IMPLÉMENTER — EVT-ACC-001 à 002 candidats via l'Outbox V8 existante |
| RabbitMQ IT complet | Test d'intégration RabbitMQ end-to-end à valider lors du déploiement Docker local |
| Validation Keycloak réelle | JWT reals (audience ard-notification-service) à créer dans le realm Keycloak local |
| Email V1 | Canal APPLICATION uniquement — EMAIL hors périmètre V1 |

---

## État Git final

- Workspace : `Ard-Al-Khair-Local-Recovered-20261208-143239`
- Branche : `local-recovered/20261208-143239`
- Commit de référence : `9bd5028`
- Modifications locales : non commitées (selon les instructions)
- Aucune opération Git d'écriture effectuée

---

## Commande de démarrage avec notification-service

```powershell
# Variables d'environnement requises en plus du .env existant :
# NOTIFICATION_DB_PASSWORD, RABBITMQ_PASSWORD

# Démarrage avec profil notification (PostgreSQL + Keycloak + RabbitMQ + Notification Service)
docker compose -f compose.yml --profile notification up -d --build --wait

# Avec Spring Cloud complet
docker compose -f compose.yml -f compose.cloud.yml --profile cloud,notification up -d --build --wait
```
