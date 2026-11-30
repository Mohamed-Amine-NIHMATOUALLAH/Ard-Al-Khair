# ADR-009 — Gestion des versions

## Contexte

Maven et les images ont des cycles de publication différents.

## Décision

Privilégier le BOM Boot, épingler les exceptions et les versions d’images.

## Justification

Limiter les combinaisons incompatibles et faciliter les mises à jour.

## Alternatives

Épingler chaque transitivité à la main.

## Conséquences

Consulter les avis éditeurs et revalider les dépendances à chaque mise à jour.

## Risques

Indisponibilité d’un registre, tags mutables et retard des correctifs.

## Statut

Stratégie validée, résolution et images à contrôler
