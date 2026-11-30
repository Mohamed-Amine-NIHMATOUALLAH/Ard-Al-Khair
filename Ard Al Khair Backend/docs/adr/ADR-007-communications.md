# ADR-007 — Communication interservices

## Contexte

Les appels immédiats et les événements ont des contraintes différentes.

## Décision

Utiliser REST et ajouter RabbitMQ au premier besoin événementiel.

## Justification

Des contrats distincts répondent à ces usages.

## Alternatives

HTTP seul ou messages seuls.

## Conséquences

Versionnement, audit, idempotence pour les flux futurs.

## Risques

Couplage synchrone et traitement de doublons.

## Statut

Validé
