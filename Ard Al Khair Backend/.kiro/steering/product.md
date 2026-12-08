# ARD AL KHAIR — Vision produit

## Description
ARD AL KHAIR est une plateforme agricole intelligente d'aide à la décision. Elle collecte des données de capteurs, intègre des modèles IA pour la détection des maladies des plantes et le calcul des doses d'irrigation, et soumet des recommandations à la validation des conseillers agricoles.

## Acteurs métier
- **AGRICULTEUR** : gère ses exploitations, parcelles, cultures et capteurs. Consulte les recommandations validées.
- **CONSEILLER_AGRICOLE** : valide ou rejette les recommandations produites par les modèles IA avant leur utilisation opérationnelle.
- **ADMINISTRATEUR** : gère les comptes, rôles, droits et audits.

## Règles métier critiques
- Les prédictions de maladies sont des hypothèses nécessitant une validation métier par un CONSEILLER_AGRICOLE avant tout usage opérationnel.
- Les décisions d'irrigation produisent les résultats OUI, NON ou DONNEES_INSUFFISANTES.
- Un compte bloqué ou désactivé ne peut pas utiliser un JWT encore valide : Access Service vérifie le statut à chaque requête.
- Les migrations Flyway déjà appliquées en production ne doivent jamais être modifiées rétroactivement.
- Ne pas modifier les modèles IA ni leurs contrats d'interface.

## Périmètre V1.0.0 — Spring Cloud Infrastructure
Finalisation des trois composants d'infrastructure :
- Config Server (port 8888) : distribution centralisée des configurations non secrètes.
- Eureka Discovery Server (port 8761) : registre et découverte des services.
- API Gateway (port 8080) : point d'entrée unique des API, sécurité OAuth2 JWT, routage vers Access Service.

Les microservices métier suivants seront développés après clôture de cette phase :
Parcel (8082), Sensor (8083), Disease (8084), Irrigation (8085), Notification (8086), History (8087).
