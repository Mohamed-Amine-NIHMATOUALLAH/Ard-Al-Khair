# ARD AL KHAIR — Smart Agriculture Platform

**Statut : Projet en cours de développement**

ARD AL KHAIR est une plateforme d’aide à la décision pour l’agriculture marocaine. L’interface Angular couvre le suivi des exploitations, des cultures, de l’irrigation et de la météo avec des données de démonstration. Le service Spring Boot implémente les comptes et les droits d’accès. Le raccordement de l’interface à l’API reste à développer.

| Dossier | Contenu |
| --- | --- |
| `Ard Al Khair frontend/` | Angular, ressources et dépendances verrouillées |
| `Ard Al Khair Backend/` | Spring Boot, Compose, PostgreSQL, Keycloak, contrats et tests |
| `docs/` | Guide de reprise et état des validations |

Le développement local utilise Node 20.19.5, npm 11.2.0, Java 21 et Docker Compose v2. Le [guide de reprise](docs/REPRISE_DEVELOPPEMENT.md) décrit le clonage, l’installation, la configuration, les commandes et les vérifications. Les projets IA sont développés séparément et leur intégration sera examinée après validation des modèles.
