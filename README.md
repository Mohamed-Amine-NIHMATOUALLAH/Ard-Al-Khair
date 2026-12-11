# ARD AL KHAIR — Smart Agriculture Platform

**Statut : Projet en cours de développement**

ARD AL KHAIR est une plateforme d’aide à la décision pour l’agriculture marocaine. L’interface Angular couvre le suivi des exploitations, des cultures, de l’irrigation et de la météo avec des données de démonstration. Le service Spring Boot implémente les comptes et les droits d’accès. Le profil et les sessions disposent d’un client API. Le domaine des parcelles et sa migration PostgreSQL sont testés séparément. Les formulaires agricoles Angular restent en démonstration de session.

| Dossier | Contenu |
| --- | --- |
| `Ard Al Khair frontend/` | Angular, ressources et dépendances verrouillées |
| `Ard Al Khair Backend/` | Spring Boot, Compose, PostgreSQL, Keycloak, contrats et tests |
| `Ard Al Khair AI/` | Moteur Python de prévision TimesFM et de calcul d’irrigation FAO-56 |
| `docs/` | Guide de reprise et état des validations |

Le backend réunit Access, Parcel, Sensor, Irrigation et Notification. Config Server centralise la configuration Spring Cloud, Discovery Server enregistre les services et API Gateway expose leurs routes. Le service Spring Boot Irrigation porte la logique applicative. Le moteur Python fournit les prévisions et les calculs scientifiques.

Le développement local utilise Node 20.19.5, npm 11.2.0, Java 21, Docker Compose v2 et Python 3.12. Le [guide de reprise](docs/REPRISE_DEVELOPPEMENT.md) détaille l’installation du projet. Le [guide du moteur IA](Ard%20Al%20Khair%20AI/irrigation-engine/README.md) décrit le démarrage, la récupération du modèle et le protocole privé requis. La validation globale reste à réaliser.

[Audit frontend/backend et résultats de validation](docs/fullstack-audit/RAPPORT_FINAL.md)
