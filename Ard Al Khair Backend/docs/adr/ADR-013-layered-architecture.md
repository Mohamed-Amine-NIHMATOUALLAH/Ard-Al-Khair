# ADR-013 — Adoption de l'architecture en couches (Layered Architecture)

## Contexte

ADR-004 avait validé l'architecture hexagonale (ports et adaptateurs) pour les services métier.
Après la mise en œuvre sur Access Service et le démarrage de Notification Service, le retour d'expérience indique :
- Complexité de navigation augmentée (domain/application/infrastructure/presentation).
- Interfaces redondantes (port in/out) sans bénéfice de découplage réel dans le contexte du projet.
- Ralentissement du développement sans contrepartie en flexibilité.

## Décision

**Remplacer l'architecture hexagonale par une architecture en couches simple** pour l'ensemble des microservices métier (Notification, Access, Parcel, Sensor, Disease, Irrigation, History).

Structure cible :
```
ma.ardalkhair.{service}/
├── config/        (Spring, Sécurité, RabbitMQ)
├── dtos/          (request/ et response/)
├── entities/      (JPA, invariants métier)
├── enums/         (types métier)
├── exceptions/    (exceptions + handler global)
├── repositories/  (Spring Data JPA)
├── restcontrollers/ (REST, DTOs uniquement)
├── schedulers/    (traitements planifiés)
├── services/      (métier + transactions)
├── messaging/     (consumer/ events/ producer/)
└── ServiceApplication.java
```

## Justification

- Conventions Spring Boot standards, immédiatement lisibles par tout développeur Java.
- Réduction de la surface du code sans perte fonctionnelle.
- Les invariants métier restent dans les entités (pas dans des records purs).
- Les contrats REST, événementiels, les migrations Flyway et les tests existants sont conservés.
- Les règles de couches sont vérifiées par ArchUnit (restcontrollers → pas de repositories directs).

## Remplacement

**Remplace ADR-004** (architecture hexagonale) pour les services métier.
ADR-004 reste applicable aux composants techniques (Config, Discovery, Gateway).

## Conséquences

- Notification Service : implémenté directement en layered architecture.
- Access Service : migration progressive à effectuer lors de la prochaine intervention planifiée.
- Parcel, Sensor, Disease, Irrigation, History : architecture en couches dès leur création/finalisation.
- Les règles ArchUnit sont mises à jour pour vérifier la layered architecture.

## Statut

**Validé — 10 décembre 2026**
