# ADR-003 — Java, Spring Boot et Maven

## Contexte

Le POM initial déclare Boot 4.2.0 et Java 21.

## Décision

Conserver Boot 4.2.0 avec Java 21 et Maven Wrapper.

## Justification

Version stable, Springdoc 3.2.1 compatible. Spring Security, Flyway et Testcontainers sont gérés par Boot.

## Alternatives

Boot 4.1 avec Spring Cloud 2025.1 à partir de 2025.1.2, ou Boot 3.5.

## Conséquences

Aucun Spring Cloud dans Access Service. La matrice Spring Cloud consultée ne couvre pas Boot 4.2.

## Risques

Vérifier à nouveau l’alignement pour le futur Gateway.

## Statut

Java et Maven validés, alignement Cloud à valider plus tard

[Spring Boot](https://docs.spring.io/spring-boot/system-requirements.html) · [Spring Cloud](https://spring.io/projects/spring-cloud/) · [Springdoc](https://springdoc.org/#what-is-the-compatibility-matrix-of-springdoc-openapi-with-spring-boot) · [BOM Spring Boot](https://docs.spring.io/spring-boot/appendix/dependency-versions/coordinates.html)
