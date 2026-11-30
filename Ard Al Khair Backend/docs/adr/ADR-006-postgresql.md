# ADR-006 — Isolation des bases PostgreSQL

## Contexte

Une instance locale sert plusieurs composants.

## Décision

Créer une base et un rôle par composant.

## Justification

Éviter l’accès transversal aux données.

## Alternatives

Instances séparées ou schémas partagés.

## Conséquences

Flyway par service et sauvegardes coordonnées.

## Risques

Panne de l’instance commune et ACL à contrôler en intégration.

## Statut

Validé
