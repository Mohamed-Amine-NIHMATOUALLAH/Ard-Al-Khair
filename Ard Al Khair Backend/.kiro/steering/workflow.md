# ARD AL KHAIR — Méthode de travail

## Boucle de travail autonome
AUDIT → IMPLÉMENTATION → COMPILATION → TEST → DIAGNOSTIC → CORRECTION → NOUVEAU TEST → VALIDATION

Toujours inspecter les fichiers réels avant de modifier quoi que ce soit.
Appliquer les modifications directement dans le projet — ne pas fournir de code à copier manuellement.

## Priorités
**P0 — Obligatoire immédiatement** : compilation, démarrage, sécurité, configuration distante, découverte, routage réel, non-régression Access Service, Docker, validation finale.

**P1 — Qualité professionnelle** : tests complémentaires, couverture, résilience, observabilité, documentation, reproductibilité, préparation Git.

**P2 — Facultatif** : optimisations non essentielles, refactorisations cosmétiques, HA avancée, infrastructure de production supplémentaire.

Ne pas laisser les tâches P2 retarder la livraison.

## Règles d'exécution
- Vérifier l'état Git avant toute modification (`git status`, `git log --oneline`).
- Ne jamais supposer les versions : lire les POM et les fichiers de configuration.
- Réutiliser les dépendances Maven déjà téléchargées. Ne pas supprimer les caches.
- Tests ciblés pendant les corrections, campagne `clean verify` complète à la fin.
- Ne pas répéter tous les tests après chaque modification mineure.
- Ne pas demander de confirmation pour les corrections mineures.

## Docker
- Vérifier d'abord `npipe:////./pipe/docker_engine`, puis `npipe:////./pipe/dockerDesktopLinuxEngine`.
- Utiliser `Invoke-ValidationNative` (défini dans `docs/validation/NativeValidation.ps1`) pour toutes les commandes natives.
- Ne jamais exécuter : `docker compose down -v`, `docker system prune`, ou toute suppression de volume.
- Ne pas toucher aux autres projets Docker de la machine.

## Instantané de livraison
Le script `Validate-SpringCloudInfrastructure.ps1` crée un instantané isolé à partir du tag `access-service-v1.0.0` avec les fichiers nécessaires copiés par-dessus. Parcel Service est exclu. Le profil `parcel-development` est retiré du POM de livraison.

## Fichier de suivi
`docs/validation/KIRO_SPRING_CLOUD_PROGRESS.md` — mettre à jour après chaque étape significative.
Ne stocker aucun secret dans ce fichier.
