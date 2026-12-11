# Architecture backend

Access Service est le premier module exécutable. Le projet parent définit la chaîne Maven et les versions communes. Chaque futur service possède son déploiement, ses migrations et son propre utilisateur PostgreSQL. Le réseau bridge Compose dédié relie les services et les ports publiés sont liés à la boucle locale.

| Composant cible | Responsabilité |
|---|---|
| api-gateway | Point d’entrée et routage |
| parcel-service | Parcelles appartenant à l’agriculteur authentifié — première tranche CRUD implémentée |
| sensor-service | Capteurs et mesures IoT — première tranche CRUD et historique implémentée |
| disease-service | Prédictions et validation par le conseiller |
| irrigation-service | Décisions et planification après validation par le conseiller |
| notification-service | Acheminement des notifications |
| history-service | Consultation de l’historique |

Les flux synchrones utilisent REST. RabbitMQ et les contrats événementiels versionnés seront introduits lorsqu'un premier flux les justifiera. GitHub Actions exécutera la validation dans une phase ultérieure. Les futurs services IA Python/FastAPI serviront les modèles via des contrats propres, indépendamment de leurs dépôts et pipelines actuels.

## Architecture hexagonale

Le domaine Java est indépendant. L’application orchestre les cas d’usage via ses ports entrants et sortants. L’infrastructure héberge la sécurité et les futurs adaptateurs PostgreSQL et Keycloak. Les contrôleurs seront des adaptateurs entrants et utiliseront des DTO distincts avec validation Jakarta. Aucun package vide ou classe métier de remplissage n'est requis pour vérifier ces règles.

## Conventions REST

Utiliser `/api/v1/`, JSON, les codes HTTP adaptés, Problem Details RFC 9457, des horodatages UTC et OpenAPI. Paginer les collections selon le besoin. Vérifier côté serveur les droits et la propriété des ressources. Chaque service possède ses entités JPA et sa base. Chaque contrat REST ou événementiel est versionné.
