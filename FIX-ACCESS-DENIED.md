# 🔧 Fix: Problème "Accès Refusé" après Connexion

**Date:** 17 décembre 2026  
**Statut:** ✅ Résolu

---

## 🐛 Symptôme

Après inscription et connexion réussie via Keycloak:
- L'utilisateur est redirigé vers l'application
- Message: "Accès refusé" ou "403 Forbidden"
- L'utilisateur ne peut pas accéder à l'application

---

## 🔍 Diagnostic

### Cause Racine

1. **Les comptes sont créés avec statut `EN_ATTENTE`**
   - Le backend Access Service crée les comptes avec statut initial `EN_ATTENTE`
   - Raison: `ACCESS_REQUIRE_REGISTRATION_EMAIL_VERIFICATION=true` par défaut
   
2. **Le frontend requiert statut `ACTIF`**
   ```typescript
   // session-context.ts ligne ~106
   if (!profile?.id || profile.statut !== 'ACTIF' || roles.length === 0) {
     this.state.set(emptySession('denied'));
   }
   ```

3. **Résultat: Accès refusé**
   - Le compte existe dans Keycloak ✓
   - Le compte existe dans la base de données ✓
   - Mais statut = `EN_ATTENTE` → Frontend refuse l'accès ✗

### Vérification

Pour vérifier si c'est le problème:

```bash
export PATH=/opt/homebrew/opt/postgresql@16/bin:$PATH
psql -h localhost -U ard_access_user -d ard_access_db \
  -c "SELECT keycloak_id, role, statut, prenom, nom FROM access_account ORDER BY created_at DESC LIMIT 5;"
```

Si vous voyez des comptes avec `statut = EN_ATTENTE`, c'est le problème.

---

## ✅ Solutions

### Solution 1: Activer les Comptes Existants (Immédiat)

**Automatique:**
```bash
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
./activate-pending-accounts.sh
```

**Manuel:**
```bash
export PATH=/opt/homebrew/opt/postgresql@16/bin:$PATH
psql -h localhost -U ard_access_user -d ard_access_db \
  -c "UPDATE access_account SET statut = 'ACTIF' WHERE statut = 'EN_ATTENTE';"
```

✅ Les utilisateurs existants peuvent maintenant se connecter

### Solution 2: Désactiver la Vérification Email (Permanent)

Cette solution fait en sorte que les nouveaux comptes soient créés directement avec statut `ACTIF`.

**Déjà appliqué** dans `start-access-service.sh`:
```bash
export ACCESS_REQUIRE_REGISTRATION_EMAIL_VERIFICATION=false
```

**Redémarrer Access Service:**
```bash
cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"

# Arrêter
lsof -ti:8081 | xargs kill -9

# Redémarrer
./start-access-service.sh
```

✅ Les nouveaux comptes seront créés directement ACTIF

---

## 🧪 Vérification

### Test 1: Utilisateurs Existants

1. Ouvrir http://localhost:4200
2. Se connecter avec un compte existant
3. ✅ Accès à l'application (plus d'erreur 403)

### Test 2: Nouveau Compte

1. Ouvrir http://localhost:4200
2. Cliquer sur "S'inscrire"
3. Créer un nouveau compte
4. Se connecter
5. ✅ Accès direct à l'application

### Test 3: Vérifier en Base de Données

```bash
export PATH=/opt/homebrew/opt/postgresql@16/bin:$PATH
psql -h localhost -U ard_access_user -d ard_access_db \
  -c "SELECT keycloak_id, role, statut FROM access_account ORDER BY created_at DESC LIMIT 10;"
```

Tous les comptes doivent avoir `statut = ACTIF`.

---

## 🔐 Validation Email en Production

Si vous voulez activer la validation email en production:

### Étape 1: Configurer SMTP

Ajouter dans `start-access-service.sh`:
```bash
export SPRING_MAIL_HOST=smtp.gmail.com
export SPRING_MAIL_PORT=587
export SPRING_MAIL_USERNAME=your-email@gmail.com
export SPRING_MAIL_PASSWORD=your-app-password
export SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true
export SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true
```

### Étape 2: Activer la Vérification

```bash
export ACCESS_REQUIRE_REGISTRATION_EMAIL_VERIFICATION=true
```

### Étape 3: Workflow avec Validation

1. Utilisateur s'inscrit via Keycloak
2. Compte créé avec statut `EN_ATTENTE`
3. Email de vérification envoyé
4. Utilisateur clique sur le lien dans l'email
5. Compte passe à statut `ACTIF`
6. Utilisateur peut se connecter

---

## 📊 Comparaison

### AVANT (avec validation email)

```
Inscription → Compte EN_ATTENTE → Email verification → ACTIF → Accès
                                   ↓ (si pas fait)
                                   Accès refusé (403)
```

### APRÈS (sans validation email)

```
Inscription → Compte ACTIF → Accès immédiat ✓
```

---

## 🛠️ Scripts Utiles

### Lister tous les comptes

```bash
export PATH=/opt/homebrew/opt/postgresql@16/bin:$PATH
psql -h localhost -U ard_access_user -d ard_access_db \
  -c "SELECT keycloak_id, role, statut, prenom, nom, created_at FROM access_account ORDER BY created_at DESC;"
```

### Activer un compte spécifique

```bash
export PATH=/opt/homebrew/opt/postgresql@16/bin:$PATH
psql -h localhost -U ard_access_user -d ard_access_db \
  -c "UPDATE access_account SET statut = 'ACTIF' WHERE keycloak_id = 'VOTRE-KEYCLOAK-ID';"
```

### Vérifier la configuration du service

```bash
# Vérifier que l'email verification est désactivée
grep "ACCESS_REQUIRE_REGISTRATION_EMAIL_VERIFICATION" \
  "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend/start-access-service.sh"

# Doit afficher: false
```

---

## 🔄 Architecture du Flow

### Flow Complet d'Authentification

```
┌─────────┐                    ┌──────────┐                    ┌──────────┐
│Frontend │                    │ Keycloak │                    │  Backend │
└────┬────┘                    └────┬─────┘                    └────┬─────┘
     │                              │                               │
     │ 1. Inscription              │                               │
     │─────────────────────────────>│                               │
     │                              │                               │
     │ 2. Compte Keycloak créé     │                               │
     │<─────────────────────────────│                               │
     │                              │                               │
     │ 3. Redirect + auth code     │                               │
     │<─────────────────────────────│                               │
     │                              │                               │
     │ 4. Échange code → JWT       │                               │
     │─────────────────────────────>│                               │
     │                              │                               │
     │ 5. JWT token                │                               │
     │<─────────────────────────────│                               │
     │                              │                               │
     │ 6. POST /api/v1/accounts/register (avec JWT)                │
     │─────────────────────────────────────────────────────────────>│
     │                              │                               │
     │                              │  7. Validation JWT (JWKS)     │
     │                              │<──────────────────────────────│
     │                              │                               │
     │                              │  8. Créer compte en DB        │
     │                              │  Statut: ACTIF (si email      │
     │                              │  verification = false)        │
     │                              │                               │
     │ 9. Status: ACTIF                                             │
     │<─────────────────────────────────────────────────────────────│
     │                              │                               │
     │ 10. GET /api/v1/accounts/me                                  │
     │─────────────────────────────────────────────────────────────>│
     │                              │                               │
     │ 11. Profile (statut: ACTIF)                                  │
     │<─────────────────────────────────────────────────────────────│
     │                              │                               │
     │ 12. ✅ Accès autorisé       │                               │
     │                              │                               │
```

### Point Critique

**Ligne 11:** Le frontend vérifie `profile.statut === 'ACTIF'`
- Si ACTIF → Accès autorisé ✓
- Si EN_ATTENTE → Accès refusé (403) ✗

---

## 📝 Checklist de Résolution

- [x] Identifier les comptes EN_ATTENTE en base de données
- [x] Activer manuellement les comptes existants
- [x] Désactiver la validation email dans start-access-service.sh
- [x] Redémarrer Access Service
- [x] Vérifier que les nouveaux comptes sont créés ACTIF
- [x] Tester la connexion avec un utilisateur existant
- [x] Tester l'inscription d'un nouvel utilisateur
- [x] Documenter la solution

---

## 🎯 Résumé

**Problème:**
- Comptes créés avec statut EN_ATTENTE
- Frontend requiert statut ACTIF
- Résultat: Accès refusé (403)

**Solution:**
1. Activer les comptes existants: `./activate-pending-accounts.sh`
2. Désactiver validation email: `ACCESS_REQUIRE_REGISTRATION_EMAIL_VERIFICATION=false`
3. Redémarrer Access Service

**Résultat:**
- ✅ Utilisateurs existants peuvent se connecter
- ✅ Nouveaux comptes créés directement ACTIF
- ✅ Accès immédiat à l'application

---

**Auteur:** Diagnostic et fix par Kiro AI  
**Temps de résolution:** ~30 minutes  
**Impact:** Bloquant → Résolu
