# Instructions backend ARD AL KHAIR

- Préserver le frontend, les modèles IA, les données, les poids et les pipelines Python.
- Utiliser Java 21, Spring Boot, Maven Wrapper et un module Maven par microservice. Importer les BOM officielles et centraliser les versions supplémentaires au parent. Préférer les versions GA prises en charge.
- Utiliser des noms de type explicites, des packages en minuscules et l'injection par constructeur. Garder le domaine indépendant de Spring et JPA. Passer par les ports entre les cas d’usage et les adaptateurs. Les contrôleurs ne dépendent pas des repositories ni des entités JPA.
- Utiliser une base et un rôle PostgreSQL dédiés par service, sans superutilisateur côté Java. Versionner les migrations Flyway, préserver les migrations appliquées et utiliser Hibernate validate.
- Déléguer l'authentification à Keycloak OIDC. Vérifier signature asymétrique, émetteur, audience et échéance. Laisser les secrets dans l’environnement et appliquer les droits côté serveur.
- Utiliser /api/v1/, DTO distincts, validation Jakarta, Problem Details RFC 9457, OpenAPI, UTC et pagination si nécessaire.
- Versionner les contrats REST et les futurs contrats RabbitMQ. Éviter tout partage de tables ou d’entités interservices.
- Verrouiller les images Docker, exécuter Java sous un UID non-root et protéger les volumes. Vérifier les ports et l’état des services avant démarrage.
- Exécuter Maven, les tests unitaires, ArchUnit et l'intégration Testcontainers selon la disponibilité du moteur. Consigner les commandes, erreurs, blocages et résultats réels. Un test ignoré ne vaut pas un succès.
- Actualiser ADR, conventions et rapport de validation. Demander la validation explicite avant toute nouvelle phase. Préserver l’historique Git et obtenir l’accord explicite avant commit ou push.
