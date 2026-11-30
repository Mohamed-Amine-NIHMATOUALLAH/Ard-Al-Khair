# ADR-005 — Keycloak et OAuth2/OIDC

## Contexte

Le système distingue identité et compte métier.

## Décision

Employer Keycloak et OAuth2/OIDC avec JWT RS256.

## Justification

Centraliser les identités, les sessions et les secrets.

## Alternatives

Authentification propre à chaque service.

## Conséquences

Ressource serveur dédiée, stratégies d’état et rôle à implémenter avant les APIs métier.

## Risques

JWT déjà émis, divergence d’état et de droits.

## Statut

Technologie validée, callback et règles de projection à valider
