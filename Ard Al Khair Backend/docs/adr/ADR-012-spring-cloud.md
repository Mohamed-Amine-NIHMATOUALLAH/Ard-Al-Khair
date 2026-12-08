# ADR-012 — Config, Eureka et Gateway

## Contexte

Access Service est référencé par le tag access-service-v1.0.0 au commit 2ce67fb. Le POM parent utilise Spring Boot 4.2.0, dont le BOM fixe Spring Security 7.2.0. Le projet impose Java 21 et le Wrapper distribue Maven 3.10.2.

## Décision

Importer le BOM Spring Cloud 2026.0.0, publié en version GA et construit sur Spring Boot 4.2.0. Conserver le contrôle de compatibilité. Utiliser Config Server, Eureka autonome et Gateway Server WebFlux avec LoadBalancer. L’architecture hexagonale reste réservée aux services métier.

Les configurations partagées restent dans la source versionnée de Config Server en développement. En production, le serveur peut lire une source Git privée avec révision verrouillée. Une liste de propriétés publiables borne les réponses. Les credentials de clients, clés et secrets métier viennent de l’environnement d’exécution.

Access Service n’embarque les clients Cloud qu’avec le profil Maven spring-cloud. Le profil d’exécution cloud impose l’import direct de Config Server et l’enregistrement Eureka. Garder le module Parcel détectable quand son POM local existe. La livraison peut ainsi être construite sur un instantané Git dépourvu des fichiers Parcel en cours.

## Conséquences

Gateway et Access valident indépendamment les JWT. La passerelle applique des routes versionnées, transmet le même bearer token et laisse Access vérifier les statuts des comptes, permissions et exigences MFA. Eureka conserve son mécanisme d’auto-préservation. Après une panne brutale, les clients peuvent donc encore voir une instance périmée pendant la convergence et recevoir une erreur de connexion.

L’assemblage Docker Compose documenté est local. Les échanges HTTP Basic de Config et Eureka doivent être protégés par TLS et une politique réseau en déploiement distribué. Une instance unique de Config ou d’Eureka reste un point de panne et la limite Gateway est locale à chaque instance.

[Annonce Spring Cloud 2026.0.0](https://spring.io/blog/2026/11/20/spring-cloud-2026-0-0-has-been-released/)


## Correction post-livraison — 8 décembre 2026

Le contrôleur `PublishedConfiguration` doit produire `application/vnd.spring-cloud.config-server.v2+json` (avec le segment « server ») — media type natif négocié par `ConfigServicePropertySourceLocator` du client 5.1.0. L'absence de ce segment causait un HTTP 406 systématique. Corrigé dans le paramètre `produces` du `@GetMapping`.
