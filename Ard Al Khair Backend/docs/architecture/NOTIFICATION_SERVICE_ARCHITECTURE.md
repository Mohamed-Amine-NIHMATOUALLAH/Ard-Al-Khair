# Architecture — Notification Service
# ARD AL KHAIR · Version 1.0 · Statut : PROPOSÉ — EN ATTENTE DE VALIDATION

---

## 1. Identification

| Paramètre | Valeur |
|---|---|
| **Nom du module Maven** | `notification-service` |
| **Package racine** | `ma.ardalkhair.notification` |
| **Port hôte** | `8086` |
| **Base PostgreSQL** | `ard_notification_db` |
| **Utilisateur PostgreSQL** | `notification_user` (sans superuser) |
| **Spring Boot** | `4.2.0` (hérité du parent) |
| **Spring Cloud BOM** | `2026.0.0` (hérité, profil `spring-cloud`) |
| **Java** | `21` |
| **Audience JWT** | `ard-notification-service` (à créer dans Keycloak) |

---

## 2. Architecture hexagonale

Conforme à ADR-004 et aux services existants (access-service, parcel-service, sensor-service).

```
ma.ardalkhair.notification
├── domain/
│   └── model/
│       ├── Notification.java          (record immuable)
│       ├── TypeNotification.java      (enum : DIAGNOSTIC, IRRIGATION, METEO, CAPTEUR, INTERVENTION)
│       ├── Priorite.java              (enum : INFO, AVERTISSEMENT, CRITIQUE)
│       ├── StatutNotification.java    (enum : NON_LUE, LUE, ARCHIVEE)
│       ├── Rappel.java                (record — candidat V1)
│       └── TransitionNotificationInvalide.java
│
├── application/
│   ├── port/
│   │   ├── in/
│   │   │   ├── ConsulterNotifications.java
│   │   │   ├── ConsulterNotificationParId.java
│   │   │   ├── CompterNotificationsNonLues.java
│   │   │   ├── MarquerCommeLue.java
│   │   │   ├── MarquerToutesCommeLues.java
│   │   │   └── [exceptions métier]
│   │   └── out/
│   │       ├── NotificationRepository.java
│   │       ├── RappelRepository.java
│   │       ├── InboxEvenementRepository.java
│   │       └── CompteVerification.java      (port vers Access Service)
│   └── service/
│       ├── ServiceNotifications.java
│       ├── ServiceRappels.java
│       └── ConsommateurEvenements.java
│
├── infrastructure/
│   ├── config/
│   │   ├── NotificationApplication.java
│   │   └── SecurityConfig.java
│   ├── persistence/
│   │   ├── JpaNotificationRepository.java
│   │   ├── JpaRappelRepository.java
│   │   └── JpaInboxRepository.java
│   ├── security/
│   │   └── CompteVerificationAdapter.java  (appel REST Access Service)
│   └── messaging/
│       ├── RabbitMQConsumer.java
│       └── RabbitMQConfig.java
│
└── presentation/
    ├── controller/
    │   └── NotificationController.java
    └── exception/
        └── NotificationProblemHandler.java
```

---

## 3. Modèle de données préliminaire

### Table `notification`

| Colonne | Type PostgreSQL | Obligatoire | Contrainte | Justification |
|---|---|:---:|---|---|
| `id` | `uuid PRIMARY KEY` | ✅ | Généré par l'application | UUID conforme aux conventions existantes |
| `destinataire_id` | `uuid NOT NULL` | ✅ | Pas de FK inter-service | Clé externe logique vers access_account(id), pas de FK physique |
| `type_notification` | `varchar(24) NOT NULL` | ✅ | CHECK IN ('DIAGNOSTIC','IRRIGATION','METEO','CAPTEUR','INTERVENTION') | Énumération UML |
| `priorite` | `varchar(16) NOT NULL` | ✅ | CHECK IN ('INFO','AVERTISSEMENT','CRITIQUE') | Proposé |
| `statut` | `varchar(16) NOT NULL` DEFAULT 'NON_LUE' | ✅ | CHECK IN ('NON_LUE','LUE','ARCHIVEE') | Cycle de vie |
| `titre_key` | `varchar(120) NOT NULL` | ✅ | Clé de traduction | RN-NOT-026 |
| `message_key` | `varchar(120) NOT NULL` | ✅ | Clé de traduction | RN-NOT-026 |
| `parametres_json` | `jsonb` | ❌ | Peut être null | Paramètres de substitution (nom parcelle, score…) |
| `source_evenement_id` | `uuid NOT NULL` | ✅ | | Référence à l'événement d'origine |
| `source_service` | `varchar(64) NOT NULL` | ✅ | | Service producteur (ex : disease-service) |
| `reference_objet` | `varchar(80)` | ❌ | | UUID ou code de la ressource métier (analyseId, interventionId…) |
| `canal` | `varchar(16) NOT NULL` DEFAULT 'APPLICATION' | ✅ | CHECK IN ('APPLICATION','EMAIL','SMS','MOBILE') | Énumération UML CanalNotification |
| `date_creation` | `timestamptz NOT NULL` | ✅ | UTC | RN-NOT-004 |
| `date_lecture` | `timestamptz` | ❌ | Null jusqu'à première lecture | RN-NOT-012 |
| `version` | `bigint NOT NULL` DEFAULT 0 | ✅ | CHECK >= 0 | Optimistic locking RN-NOT-014 |

**Index proposés** :
- `idx_notification_destinataire_statut (destinataire_id, statut)` — requête principale GET /notifications
- `idx_notification_destinataire_creation (destinataire_id, date_creation DESC)` — tri par date
- `idx_notification_source (source_evenement_id)` — déduplication

**Unicité** :
- `UNIQUE (source_evenement_id)` — un événement ne génère qu'une notification (attention : un événement peut créer plusieurs notifications pour destinataires différents — à adapter en `UNIQUE (source_evenement_id, destinataire_id)`)

---

### Table `inbox_evenement`

Modèle calqué sur `access_outbox_operation` (V8__access_outbox.sql).

| Colonne | Type | Obligatoire | Description |
|---|---|:---:|---|
| `id` | `uuid PRIMARY KEY` | ✅ | |
| `cle_idempotence` | `varchar(200) NOT NULL UNIQUE` | ✅ | Clé de déduplication RN-NOT-018 |
| `service_producteur` | `varchar(64) NOT NULL` | ✅ | Nom du service source |
| `type_evenement` | `varchar(64) NOT NULL` | ✅ | Nom de l'événement |
| `reference_objet` | `varchar(80)` | ❌ | Ressource concernée |
| `statut` | `varchar(20) NOT NULL` | ✅ | CHECK IN ('EN_TRAITEMENT','TRAITE','ECHEC','DEAD') |
| `tentatives` | `integer NOT NULL` DEFAULT 0 | ✅ | CHECK >= 0 |
| `prochaine_tentative_a` | `timestamptz` | ❌ | Pour retry |
| `cree_a` | `timestamptz NOT NULL` | ✅ | |
| `mis_a_jour_a` | `timestamptz NOT NULL` | ✅ | |
| `derniere_erreur` | `varchar(512)` | ❌ | |
| `correlation_id` | `uuid NOT NULL` | ✅ | Traçabilité |

**Index** : `idx_inbox_cle (cle_idempotence)` — recherche de doublon

---

### Table `rappel` (V1 candidat)

| Colonne | Type | Obligatoire | Description |
|---|---|:---:|---|
| `id` | `uuid PRIMARY KEY` | ✅ | |
| `notification_id` | `uuid NOT NULL REFERENCES notification(id)` | ✅ | Notification à rappeler |
| `destinataire_id` | `uuid NOT NULL` | ✅ | Redondant pour requête directe |
| `declencher_a` | `timestamptz NOT NULL` | ✅ | Instant UTC de déclenchement |
| `statut` | `varchar(16) NOT NULL` DEFAULT 'PENDING' | ✅ | CHECK IN ('PENDING','PROCESSING','ENVOYE','ANNULE','EXPIRE') |
| `cre_a` | `timestamptz NOT NULL` | ✅ | |
| `version` | `bigint NOT NULL` DEFAULT 0 | ✅ | Optimistic locking RN-NOT-022 |

**Index** : `idx_rappel_planificateur (statut, declencher_a)` — le planificateur interroge les PENDING dont declencher_a <= now()

---

## 4. Communication interservices

### Stratégie proposée

| Besoin | Mécanisme | Justification |
|---|---|---|
| Consommation d'événements | RabbitMQ + Transactional Inbox | ADR-007 — premier besoin événementiel, at-least-once + idempotence |
| Résolution du propriétaire de parcelle | REST interne (Feign/WebClient) | Synchrone, ponctuel, résilience via circuit-breaker |
| Vérification du statut du compte | REST interne vers Access Service | Cohérence avec la politique d'Access Service |
| Pas d'appel REST vers Disease/Irrigation | — | Notification Service ne modifie pas leur état |

### Garanties

| Garantie | Mécanisme |
|---|---|
| Livraison au moins une fois | RabbitMQ (at-least-once) + ack manuel |
| Idempotence | Transactional Inbox + cle_idempotence UNIQUE |
| Persistance transactionnelle | Inbox + notification dans la même transaction |
| Reprise après redémarrage | Messages non acquittés redelivered par RabbitMQ |
| Messages invalides | Dead-letter queue après N tentatives |
| Traçabilité | correlationId propagé de l'événement à la notification |
| Versionnement | Numéro de version dans la cléIdempotence |

**Note** : RabbitMQ ne garantit pas la livraison exactement une fois (exactly-once). L'idempotence côté consommateur est la seule protection valide.

---

## 5. Canaux de diffusion — V1

| Canal | Statut V1 | Justification |
|---|---|---|
| **APPLICATION** (in-app) | ✅ Inclus | Priorité principale. Compatible avec la cloche Angular existante. |
| **EMAIL** | ⚠️ À évaluer | Mailpit est configuré dans compose.yml (profil mail-test). Ne pas dupliquer les emails d'authentification Keycloak. Inclure uniquement si justifié par un besoin métier validé. |
| **MOBILE** (push) | ❌ Hors périmètre V1 | Aucun client mobile n'existe. Fournisseur externe non validé. |
| **SMS** | ❌ Hors périmètre V1 | Fournisseur externe payant, non validé. |

**Décision proposée V1** : Canal APPLICATION uniquement. L'API REST supporte le filtrage par canal dans le modèle. Les autres canaux sont architecturalement prévus (CanalNotification dans l'UML et le modèle de données) mais non implémentés en V1.

---

## 6. Intégration Spring Cloud

Conforme à ADR-012 :

- **Config Server** : activé avec le profil Maven `spring-cloud` (comme access-service)
- **Eureka** : enregistrement avec `spring.application.name=notification-service`
- **API Gateway** : nouvelles routes `notification-v1-*` à ajouter dans une classe `NotificationRoutes`
- **Profil actif Docker** : `SPRING_PROFILES_ACTIVE=docker`
- **Config Service** : fichier `notification-service.yml` à créer dans `config-server/src/main/resources/configuration/`

---

## 7. Dépendances Maven

Calquées sur `access-service/pom.xml` :

```xml
spring-boot-starter-webmvc
spring-boot-starter-validation
spring-boot-starter-security
spring-boot-starter-security-oauth2-resource-server
spring-boot-starter-data-jpa
spring-boot-starter-flyway
spring-boot-starter-actuator
spring-boot-starter-amqp              <!-- RabbitMQ -->
spring-boot-starter-webflux           <!-- Pour WebClient vers services internes -->
springdoc-openapi-starter-webmvc-ui
micrometer-registry-prometheus
postgresql (runtime)
flyway-database-postgresql
<!-- Tests -->
spring-boot-starter-test
spring-security-test
spring-boot-testcontainers
testcontainers-postgresql
testcontainers-rabbitmq              <!-- Tests RabbitMQ réels -->
testcontainers-junit-jupiter
archunit-junit5
```

Profil Maven `spring-cloud` : `spring-cloud-starter-config` + `spring-cloud-starter-netflix-eureka-client`

---

## 8. Exigences non fonctionnelles

| Exigence | Cible | Justification |
|---|---|---|
| **Latence GET /notifications** | < 200 ms au p95 | Index sur (destinataire_id, statut) |
| **Latence GET /unread-count** | < 50 ms au p95 | Requête COUNT simple indexée |
| **Idempotence** | 100 % | RabbitMQ at-least-once |
| **Disponibilité** | Dégradée acceptable | Si indisponible, les notifications s'accumulent dans RabbitMQ |
| **Couverture domaine** | ≥ 90 % (lignes) | Conforme steering/testing.md |
| **Couverture application** | ≥ 85 % | Conforme |
| **Couverture globale** | ≥ 80 % | Conforme |
| **Isolation données** | Stricte | Pas de FK inter-service, pas de table partagée |
| **Sécurité** | OAuth2 RS256 | Conforme aux autres services |
| **Conteneur** | UID non-root | Conforme Dockerfile existants |

---

## 9. Stratégie de tests

| Couche | Type | Outil |
|---|---|---|
| Domaine (Notification, Rappel, règles métier) | Tests unitaires purs | JUnit 5, aucune dépendance Spring |
| Cas d'utilisation (ServiceNotifications) | Tests unitaires avec mocks | Mockito |
| Contrôleurs | Tests slice `@WebMvcTest` | Spring Security Test |
| Persistence | Tests Testcontainers PostgreSQL | `@DataJpaTest` + PostgreSQL container |
| Flyway | Test migration complète | Testcontainers |
| Idempotence | Test d'intégration | Testcontainers PostgreSQL + RabbitMQ |
| Autorisation | Tests slice dédiés | JWT simulés `SecurityMockMvcRequestPostProcessors` |
| Architecture hexagonale | ArchUnit rules | Calqué sur access-service |
| Concurrence (lecture simultanée) | Tests d'intégration multi-threads | Testcontainers |
| Rappels expirés au redémarrage | Test d'intégration | Simuler redémarrage avec rappels passés |
