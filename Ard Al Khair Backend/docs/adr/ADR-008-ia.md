# ADR-008 — Intégration indépendante des modèles IA

## Contexte

Les modèles et pipelines existants doivent être préservés.

## Décision

Déployer de futurs services Python/FastAPI indépendants.

## Justification

Isoler les cycles de déploiement IA et Java.

## Alternatives

Exécution embarquée dans Java.

## Conséquences

Définir des contrats d’inférence versionnés.

## Risques

Latence et dérive des modèles.

## Statut

Validé
