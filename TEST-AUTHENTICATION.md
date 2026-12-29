# 🔐 Guide de Test - Authentification et Création de Compte

## ✅ État Actuel de la Configuration

### Infrastructure
- ✅ PostgreSQL 16.16 (3 bases de données)
- ✅ RabbitMQ 4.4.2
- ✅ Keycloak 26.8.2 sur port 9090
  - Realm: `ard-al-khair`
  - Client: `ard-frontend`
  - PKCE activé (Authorization Code Flow)

### Services Backend
- ✅ API Gateway (port 8080) - 🔒 **Authentification JWT ACTIVÉE**
- ✅ Access Service (port 8081)
- ✅ Parcel Service (port 8082)
- ✅ Irrigation Service (port 8084)
- ✅ Discovery Server (port 8761)

### Frontend
- ✅ Angular (port 4200)
- ✅ Configuration OIDC vers Keycloak

---

## 🧪 Tests Automatisés

### Test 1 : Vérification du Flow d'Authentification

```bash
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
./test-auth-flow.sh
```

**Ce script vérifie:**
- ✓ Authentification requise sans token (401/403)
- ✓ Realm Keycloak accessible
- ✓ Configuration OIDC disponible
- ✓ JWKS (clés JWT) disponibles
- ✓ Page de login/registration accessible
- ✓ Gateway configuré avec JWT activé

---

## 👤 Création d'un Utilisateur de Test

### Option A : Via Script (Recommandé pour les tests)

```bash
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
./create-test-user.sh
```

Le script vous demandera:
- Prénom
- Nom
- Email
- Mot de passe

L'utilisateur sera créé directement dans Keycloak avec email vérifié.

### Option B : Via l'Interface Web

1. Ouvrir http://localhost:4200
2. Cliquer sur "S'inscrire" / "Register"
3. Remplir le formulaire d'inscription
4. Soumettre
5. Vérifier l'email si la validation email est activée

---

## 🔑 Test de Connexion

### Test Automatique (avec curl)

Après avoir créé un utilisateur:

```bash
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
./test-manual-login.sh
```

Le script va:
1. Demander vos credentials
2. Obtenir un access token depuis Keycloak
3. Afficher le contenu du JWT
4. Tester l'accès à l'API Gateway avec le token
5. Si nécessaire, inscrire l'utilisateur dans la base de données

**Note:** Ce test nécessite que le "Direct Access Grant" soit activé dans Keycloak pour le client `ard-frontend`.

### Test Manuel (via le navigateur) - **RECOMMANDÉ**

1. **Ouvrir l'application:**
   ```
   http://localhost:4200
   ```

2. **Connexion:**
   - Cliquer sur "Se connecter" / "Login"
   - Entrer email et mot de passe
   - Valider

3. **Ce qui se passe:**
   - Le frontend redirige vers Keycloak: `http://localhost:9090/realms/ard-al-khair/protocol/openid-connect/auth?...`
   - L'utilisateur entre ses credentials
   - Keycloak authentifie et génère un `code`
   - Keycloak redirige vers: `http://localhost:4200/auth/callback?code=...&state=...`
   - Le frontend échange le `code` contre un `access_token`
   - Le token est stocké dans `sessionStorage`
   - Le frontend appelle `/api/v1/accounts/me` ou `/api/v1/accounts/register`

4. **Vérification:**
   - Ouvrir les DevTools du navigateur (F12)
   - Aller dans l'onglet "Application" → "Session Storage" → `http://localhost:4200`
   - Vérifier la présence de `ard_access_token`
   - Aller dans l'onglet "Network"
   - Filtrer par "Fetch/XHR"
   - Vérifier que les requêtes vers `/api/v1/**` incluent le header:
     ```
     Authorization: Bearer eyJhbGc...
     ```

---

## 📊 Flow d'Authentification Complet

### 1. Inscription (Registration)

```
┌─────────┐                    ┌──────────┐                    ┌──────────┐
│Frontend │                    │ Keycloak │                    │  Backend │
│ (4200)  │                    │  (9090)  │                    │  (8080+) │
└────┬────┘                    └────┬─────┘                    └────┬─────┘
     │                              │                               │
     │ 1. Clic "S'inscrire"        │                               │
     │─────────────────────────────>│                               │
     │                              │                               │
     │ 2. Formulaire registration  │                               │
     │<─────────────────────────────│                               │
     │                              │                               │
     │ 3. Soumettre formulaire     │                               │
     │─────────────────────────────>│                               │
     │                              │                               │
     │ 4. Créer compte Keycloak    │                               │
     │                              │ (compte dans KC uniquement)   │
     │                              │                               │
     │ 5. Redirect avec code       │                               │
     │<─────────────────────────────│                               │
     │                              │                               │
     │ 6. Échanger code → token    │                               │
     │─────────────────────────────>│                               │
     │                              │                               │
     │ 7. Access token + refresh   │                               │
     │<─────────────────────────────│                               │
     │                              │                               │
     │ 8. POST /api/v1/accounts/register                            │
     │    + Authorization: Bearer token                             │
     │─────────────────────────────────────────────────────────────>│
     │                              │                               │
     │                              │  9. Valider JWT (JWKS)        │
     │                              │<──────────────────────────────│
     │                              │                               │
     │                              │  10. JWKS keys                │
     │                              │──────────────────────────────>│
     │                              │                               │
     │                              │  11. Créer compte en DB       │
     │                              │  (ard_access_db.comptes)      │
     │                              │                               │
     │ 12. Statut compte (PENDING/ACTIVE)                           │
     │<─────────────────────────────────────────────────────────────│
     │                              │                               │
```

### 2. Connexion (Login)

```
┌─────────┐                    ┌──────────┐                    ┌──────────┐
│Frontend │                    │ Keycloak │                    │  Backend │
└────┬────┘                    └────┬─────┘                    └────┬─────┘
     │                              │                               │
     │ 1. Clic "Se connecter"      │                               │
     │─────────────────────────────>│                               │
     │                              │                               │
     │ 2. Formulaire login         │                               │
     │<─────────────────────────────│                               │
     │                              │                               │
     │ 3. Email + Password         │                               │
     │─────────────────────────────>│                               │
     │                              │                               │
     │ 4. Vérifier credentials     │                               │
     │                              │  (base Keycloak)              │
     │                              │                               │
     │ 5. Redirect avec code       │                               │
     │<─────────────────────────────│                               │
     │                              │                               │
     │ 6. Échanger code → token    │                               │
     │─────────────────────────────>│                               │
     │                              │                               │
     │ 7. Access token + refresh   │                               │
     │<─────────────────────────────│                               │
     │                              │                               │
     │ 8. GET /api/v1/accounts/me                                   │
     │    + Authorization: Bearer token                             │
     │─────────────────────────────────────────────────────────────>│
     │                              │                               │
     │                              │  9. Valider JWT               │
     │                              │<──────────────────────────────│
     │                              │  10. JWKS keys                │
     │                              │──────────────────────────────>│
     │                              │                               │
     │                              │  11. Chercher compte en DB    │
     │                              │                               │
     │ 12. Données utilisateur (profil, statut, rôles)             │
     │<─────────────────────────────────────────────────────────────│
     │                              │                               │
```

---

## 🔍 Vérification en Base de Données

### Après inscription, vérifier que le compte est créé:

```bash
# Se connecter à PostgreSQL
export PATH=/opt/homebrew/opt/postgresql@16/bin:$PATH
psql -h localhost -U ard_access_user -d ard_access_db

# Lister les comptes
SELECT * FROM comptes ORDER BY cree_a DESC LIMIT 5;

# Vérifier le statut du compte
SELECT identifiant_keycloak, statut, cree_a FROM comptes WHERE identifiant_keycloak = 'sub-du-jwt';
```

---

## 🐛 Dépannage

### Erreur 401 après connexion

**Cause:** Le JWT n'est pas valide ou n'est pas envoyé

**Vérification:**
1. Ouvrir DevTools → Network → Vérifier le header `Authorization`
2. Vérifier les logs du Gateway:
   ```bash
   tail -f /tmp/gateway-production.log | grep -E "401|403|JWT"
   ```

**Solution:**
- Vérifier que le token est dans sessionStorage
- Vérifier que le frontend envoie bien le header Authorization
- Vérifier que Keycloak JWKS est accessible:
  ```bash
  curl http://localhost:9090/realms/ard-al-khair/protocol/openid-connect/certs
  ```

### Erreur 403 après connexion

**Cause:** Le token est valide mais l'utilisateur n'a pas les permissions

**Vérification:**
```bash
# Vérifier les logs Gateway
grep "403" /tmp/gateway-production.log | tail -5
```

**Solution:**
- Vérifier la configuration des routes dans `AccessRoutes.java`
- Vérifier que le endpoint est bien permis pour le rôle utilisateur

### Erreur 404 sur /api/v1/accounts/me

**Cause:** L'utilisateur n'est pas encore enregistré dans la base de données

**Solution:**
Appeler d'abord `/api/v1/accounts/register` après la première connexion

### Le token expire rapidement

**Cause:** Configuration de durée de vie du token dans Keycloak

**Vérification:**
```bash
# Décoder le JWT pour voir l'expiration
TOKEN="eyJhbGc..." # Votre token
echo $TOKEN | cut -d'.' -f2 | base64 -d | jq '.exp'
```

**Solution:**
- Augmenter la durée de vie des tokens dans Keycloak Admin Console
- Ou implémenter le refresh token automatique dans le frontend

---

## 📝 Checklist de Test Complet

- [ ] Tous les services démarrés
- [ ] Gateway avec `localAuthBypass: false` (authentification activée)
- [ ] Keycloak accessible sur http://localhost:9090
- [ ] Frontend accessible sur http://localhost:4200
- [ ] Script `test-auth-flow.sh` passe tous les tests
- [ ] Création d'un utilisateur via `create-test-user.sh` ou interface web
- [ ] Connexion via le navigateur réussie
- [ ] Token JWT visible dans sessionStorage
- [ ] Requêtes API incluent le header Authorization
- [ ] Pas d'erreur 401/403 après connexion
- [ ] Données utilisateur retournées par `/api/v1/accounts/me`
- [ ] Compte visible dans la base de données `ard_access_db`

---

## 📊 URLs de Vérification

| Service | URL | Usage |
|---------|-----|-------|
| **Frontend** | http://localhost:4200 | Tester inscription/connexion |
| **Keycloak Login** | http://localhost:9090/realms/ard-al-khair/account | Compte utilisateur |
| **Keycloak Admin** | http://localhost:9090/admin | Gérer les utilisateurs (admin/admin) |
| **Gateway Health** | http://localhost:8080/actuator/health | Vérifier que le Gateway est UP |
| **Keycloak JWKS** | http://localhost:9090/realms/ard-al-khair/protocol/openid-connect/certs | Clés de validation JWT |
| **OIDC Config** | http://localhost:9090/realms/ard-al-khair/.well-known/openid-configuration | Configuration OpenID |

---

## 🎯 Workflow de Test Recommandé

1. **Lancer tous les services:**
   ```bash
   cd /Volumes/DQ1/Ard-Al-Khair
   ./start-all.sh
   ```

2. **Vérifier l'authentification:**
   ```bash
   cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
   ./test-auth-flow.sh
   ```

3. **Créer un utilisateur de test:**
   ```bash
   ./create-test-user.sh
   ```
   Exemple de credentials:
   - Prénom: Jean
   - Nom: Dupont
   - Email: jean.dupont@test.com
   - Password: Test1234!

4. **Tester via le navigateur:**
   - Ouvrir http://localhost:4200
   - Se connecter avec jean.dupont@test.com / Test1234!
   - Vérifier l'accès à l'application

5. **Vérifier en base de données:**
   ```bash
   psql -h localhost -U ard_access_user -d ard_access_db -c "SELECT * FROM comptes;"
   ```

6. **Tester le workflow complet:**
   - Créer une parcelle
   - Lancer un calcul d'irrigation
   - Vérifier la persistance des données

---

**Date:** 17 décembre 2026  
**Version:** 1.0  
**Statut:** 🔒 Authentification JWT Activée
