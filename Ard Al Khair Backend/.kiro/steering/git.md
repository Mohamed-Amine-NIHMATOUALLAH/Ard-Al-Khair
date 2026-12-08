# ARD AL KHAIR — Règles Git

## État de référence
- Dépôt : `https://github.com/Mohamed-Amine-NIHMATOUALLAH/Ard-Al-Khair`
- Dernier commit publié : `2ce67fbfd4314b843d51c45f4c8cbc64f0a78585`
- Message : `feat(access-service): complete identity and access management`
- Tag publié : `access-service-v1.0.0` → ne jamais déplacer, supprimer ou recréer.

## Commits précédents
- `c017a39` : exclusion des caches locaux et des preuves brutes.
- `4631920` : initialisation du monorepo.

## Interdictions absolues
- Aucun `git reset --hard`.
- Aucun `git clean` global.
- Aucun `git checkout` écrasant des fichiers non suivis ou modifiés sans autorisation.
- Aucun `git push --force`.
- Aucune suppression de branche.
- Aucun commit, tag ou push sans autorisation explicite de l'utilisateur.
- Ne jamais déplacer le tag `access-service-v1.0.0`.

## Fichiers non suivis à préserver
Les dossiers `services/config-server`, `services/discovery-server`, `services/api-gateway`, `services/parcel-service` sont actuellement non suivis (untracked). Ils contiennent du travail réel en cours. Ne pas les supprimer.

## Angular et Parcel Service
Les modifications Angular (frontend) et Parcel Service sont locales et non commitées.
Elles doivent être préservées intégralement dans toutes les opérations.

## Tag à préparer (après validation complète)
`spring-cloud-infrastructure-v1.0.0` — uniquement après validation de bout en bout réussie et autorisation explicite.

## Module Parcel Service dans le POM
Le profil `parcel-development` dans `pom.xml` active Parcel Service uniquement si son `pom.xml` est présent.
L'instantané de livraison supprime ce profil et exclut Parcel Service.
