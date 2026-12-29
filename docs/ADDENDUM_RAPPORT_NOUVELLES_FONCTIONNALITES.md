# Complément au Rapport — Ard Al Khair (Nouvelles Fonctionnalités)

Document prêt à intégrer dans `Rapport_Ard_Al_Khair_final.pdf` (98 pages).

---

## 1. Chapitre 2 — Fonctionnalités ajoutées

### 2.x Assistant IA RAG local (Chatbot PDF)
- **Import et indexation de documents PDF** : les utilisateurs peuvent importer des rapports PDF (catégories *PDF Maladie*, *PDF Irrigation*, *Général*). Le texte est extrait côté serveur (`pypdf`), découpé en passages (*chunks*) et vectorisé localement.
- **Recherche sémantique & réponses contextualisées (RAG)** : chaque question est comparée aux passages indexés via similarité cosinus sur les embeddings générés localement par **`embeddinggemma:latest`**, puis transmise au modèle local **`llama3.2:latest`** (via Ollama) qui formule une réponse structurée en français avec citation des sources.
- **Historique des conversations** : toutes les discussions sont enregistrées dans SQLite (`rag_chat.db`) et accessibles depuis l'interface flottante **Assistant IA**.
- **Transfert vers le conseiller agricole** : depuis toute conversation avec le chatbot, l'agriculteur peut cliquer sur **« Transférer cette conversation au conseiller »** pour transmettre automatiquement un résumé structuré des échanges dans la messagerie du conseiller.

### 2.x Messagerie bidirectionnelle Agriculteur ↔ Conseiller
- Échanges directs et asynchrones entre les profils **`AGRICULTEUR`** et **`CONSEILLER_AGRICOLE`**.
- Prise en charge des messages simples et des transferts de conversations provenant du Chatbot RAG.
- Persistance des fils de discussion dans le service dédié (`rag-chat-service`, port `8020`).

### 2.x Double authentification (2FA / TOTP — Google & Microsoft Authenticator)
- Activation de l'authentification à deux facteurs via **Keycloak (`CONFIGURE_TOTP`)**.
- Compatibilité native avec **Google Authenticator** et **Microsoft Authenticator** (codes à usage unique à 6 chiffres).
- Sécurisation des espaces sensibles (`ADMINISTRATEUR` et `CONSEILLER_AGRICOLE`) et réinitialisation de la clé OTP depuis la console Keycloak.

### 2.x Améliorations de l'espace Conseiller & Irrigation
- **Espace Conseiller 3D** : refonte de la vue héro et des cartes KPI, affichage des **noms réels des parcelles** à la place des UUID bruts, remplacement des libellés techniques (*Données incomplètes*) par des indications métier (*Vérification terrain*, *À estimer*), téléchargement PDF direct et validation/rejet notifiant l'agriculteur.
- **Planification & recalculs d'irrigation** : ajout du bouton **`+ Créer un plan`** dans le calendrier mensuel, harmonisation des statuts en français et persistance locale (`localStorage`) des paramètres d'analyse.
- **Internationalisation (AR)** : complétion des traductions arabes du tableau de bord, de la barre latérale et des modales de déconnexion.

---

## 2. Section Technologies — Nouvelles technologies intégrées

| Technologie | Rôle dans Ard Al Khair |
|---|---|
| **Ollama** | Exécution locale et gratuite de modèles de langage (LLM) sans dépendance cloud |
| **`llama3.2:latest`** | Modèle génératif local utilisé par le chatbot agricole RAG (réponses en français) |
| **`embeddinggemma:latest`** | Modèle local d'embeddings vectoriels pour la recherche sémantique sur les PDF |
| **FastAPI + Uvicorn** | Microservice Python (`rag-chat-service`, port `8020`) pour le RAG et la messagerie |
| **pypdf** | Extraction du texte depuis les rapports PDF de maladie et d'irrigation |
| **SQLite (`rag_chat.db`)** | Persistance légère des documents indexés, vecteurs, conversations et messages |
| **Keycloak TOTP (2FA)** | Double authentification compatible **Google Authenticator** et **Microsoft Authenticator** |

---

## 3. Chapitre 5 — Démonstration & Captures d'écran

### Scénario 1 : Connexion sécurisée 2FA (Google / Microsoft Authenticator)
1. Accéder à `http://127.0.0.1:4200` et cliquer sur **Se connecter**.
2. Saisir les identifiants `admin.demo@ardalkhair.local` puis valider le code à 6 chiffres dans **Google Authenticator** ou **Microsoft Authenticator**.
3. Vérifier la redirection automatique vers **`/administration`** (rôle `ADMINISTRATEUR` synchronisé entre Keycloak et PostgreSQL `access_account`).

### Scénario 2 : Chatbot IA RAG sur PDF (Ollama local)
1. Ouvrir le bouton flottant **« Assistant IA »** en bas à droite.
2. Sélectionner la catégorie (*PDF Maladie* ou *PDF Irrigation*) et importer un rapport PDF.
3. Poser une question (ex. *« quantité d'eau »* ou *« donne moi idée sur ce rapport »*).
4. Vérifier la réponse générée localement par **`llama3.2:latest`** accompagnée des sources citées et son ajout dans l'historique.

### Scénario 3 : Transfert de conversation & Messagerie Agriculteur ↔ Conseiller
1. Cliquer sur **« ↗ Transférer cette conversation au conseiller »**.
2. Ouvrir l'onglet **Messages** (ou se connecter avec `conseiller.demo@ardalkhair.local`).
3. Vérifier la réception du fil **`Transfert Chatbot : quantité d'eau`** contenant le résumé des échanges avec l'assistant IA, puis envoyer une réponse directe.

### Scénario 4 : Espace Conseiller & Planification d'irrigation
1. Ouvrir **`/conseiller/irrigation`** : vérifier l'affichage des noms de parcelles, des statuts métier (`Vérification terrain`) et des boutons **PDF** / **Ouvrir**.
2. Ouvrir la planification d'irrigation et créer un créneau via **`+ Créer un plan`** pour vérifier son apparition dans le calendrier mensuel.
