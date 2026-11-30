# ADR-004 — Architecture hexagonale

## Contexte

Le domaine évolue indépendamment des intégrations.

## Décision

Utiliser ports et adaptateurs avec règles ArchUnit.

## Justification

Isoler le métier du framework et de la persistance.

## Alternatives

Architecture en couches couplées à Spring.

## Conséquences

Créer les modules de packages au fil des cas d’usage.

## Risques

Règles vacuement satisfaites pour les packages métier encore absents.

## Statut

Validé
