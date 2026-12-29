#!/bin/bash
# Test automatisé du flux d'authentification avec Keycloak

set -e

GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

echo "════════════════════════════════════════════════════════════════"
echo "🧪 Test du Flux d'Authentification Keycloak"
echo "════════════════════════════════════════════════════════════════"
echo ""

# Variables Keycloak
KEYCLOAK_URL="http://localhost:9090"
REALM="ard-al-khair"
CLIENT_ID="ard-frontend"
REDIRECT_URI="http://localhost:4200/auth/callback"

echo -e "${BLUE}1. Vérification que l'authentification est requise${NC}"
echo "   Test d'accès à /api/v1/accounts/me sans token..."
RESPONSE=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/api/v1/accounts/me)
if [ "$RESPONSE" == "401" ]; then
    echo -e "   ${GREEN}✓${NC} Authentification requise (HTTP 401) - Correct !"
elif [ "$RESPONSE" == "403" ]; then
    echo -e "   ${GREEN}✓${NC} Accès interdit sans token (HTTP 403) - Correct !"
else
    echo -e "   ${RED}✗${NC} Réponse inattendue: HTTP $RESPONSE"
fi

echo ""
echo -e "${BLUE}2. Vérification des endpoints Keycloak${NC}"

# Vérifier le realm
echo "   • Realm ard-al-khair..."
REALM_CHECK=$(curl -s "$KEYCLOAK_URL/realms/$REALM" | jq -r '.realm' 2>/dev/null)
if [ "$REALM_CHECK" == "ard-al-khair" ]; then
    echo -e "     ${GREEN}✓${NC} Realm accessible"
else
    echo -e "     ${RED}✗${NC} Realm non accessible"
    exit 1
fi

# Vérifier la configuration OIDC
echo "   • Configuration OpenID Connect..."
ISSUER=$(curl -s "$KEYCLOAK_URL/realms/$REALM/.well-known/openid-configuration" | jq -r '.issuer' 2>/dev/null)
if [ "$ISSUER" == "$KEYCLOAK_URL/realms/$REALM" ]; then
    echo -e "     ${GREEN}✓${NC} OIDC configuration disponible"
else
    echo -e "     ${RED}✗${NC} Configuration OIDC non disponible"
    exit 1
fi

# Vérifier JWKS
echo "   • JWKS (clés de validation JWT)..."
JWKS_KEYS=$(curl -s "$KEYCLOAK_URL/realms/$REALM/protocol/openid-connect/certs" | jq '.keys | length' 2>/dev/null)
if [ "$JWKS_KEYS" -gt 0 ]; then
    echo -e "     ${GREEN}✓${NC} $JWKS_KEYS clé(s) disponible(s)"
else
    echo -e "     ${RED}✗${NC} Aucune clé JWKS disponible"
    exit 1
fi

echo ""
echo -e "${BLUE}3. Vérification du client ard-frontend${NC}"
echo "   Note: Pour vérifier le client, il faut utiliser l'API Admin de Keycloak"
echo "   • Redirect URI configuré: $REDIRECT_URI"
echo "   • Client ID: $CLIENT_ID"
echo -e "   ${YELLOW}ℹ${NC}  Vérification manuelle recommandée dans l'admin console"

echo ""
echo -e "${BLUE}4. Test du flow d'authentification (simulation)${NC}"

echo "   Étape 1: Génération d'un code_verifier PKCE"
CODE_VERIFIER=$(openssl rand -base64 32 | tr -d '=' | tr '+/' '-_')
echo -e "   ${GREEN}✓${NC} Code verifier généré"

echo ""
echo "   Étape 2: Génération du code_challenge"
CODE_CHALLENGE=$(echo -n "$CODE_VERIFIER" | openssl dgst -sha256 -binary | base64 | tr -d '=' | tr '+/' '-_')
echo -e "   ${GREEN}✓${NC} Code challenge généré"

echo ""
echo "   Étape 3: Construction de l'URL d'autorisation"
AUTH_URL="$KEYCLOAK_URL/realms/$REALM/protocol/openid-connect/auth"
AUTH_PARAMS="client_id=$CLIENT_ID&redirect_uri=$REDIRECT_URI&response_type=code&scope=openid%20profile%20email&code_challenge=$CODE_CHALLENGE&code_challenge_method=S256"
FULL_AUTH_URL="$AUTH_URL?$AUTH_PARAMS"
echo -e "   ${GREEN}✓${NC} URL d'autorisation construite"

echo ""
echo "   Étape 4: Test d'accès à la page de login"
LOGIN_RESPONSE=$(curl -s -o /dev/null -w "%{http_code}" "$FULL_AUTH_URL")
if [ "$LOGIN_RESPONSE" == "200" ]; then
    echo -e "   ${GREEN}✓${NC} Page de login accessible (HTTP 200)"
elif [ "$LOGIN_RESPONSE" == "302" ] || [ "$LOGIN_RESPONSE" == "303" ]; then
    echo -e "   ${GREEN}✓${NC} Redirection vers login (HTTP $LOGIN_RESPONSE)"
else
    echo -e "   ${YELLOW}⚠${NC}  Réponse HTTP $LOGIN_RESPONSE (peut être normal)"
fi

echo ""
echo -e "${BLUE}5. Test du endpoint de registration${NC}"
REG_URL="$KEYCLOAK_URL/realms/$REALM/protocol/openid-connect/registrations"
REG_PARAMS="client_id=$CLIENT_ID&redirect_uri=$REDIRECT_URI&response_type=code&scope=openid%20profile%20email"
REG_RESPONSE=$(curl -s -o /dev/null -w "%{http_code}" "$REG_URL?$REG_PARAMS")
if [ "$REG_RESPONSE" == "200" ] || [ "$REG_RESPONSE" == "302" ] || [ "$REG_RESPONSE" == "303" ]; then
    echo -e "   ${GREEN}✓${NC} Page d'inscription accessible (HTTP $REG_RESPONSE)"
else
    echo -e "   ${YELLOW}⚠${NC}  Réponse HTTP $REG_RESPONSE"
fi

echo ""
echo -e "${BLUE}6. Vérification de l'intégration Gateway ↔ Keycloak${NC}"
echo "   • Gateway URL: http://localhost:8080"
echo "   • Keycloak Issuer: $KEYCLOAK_URL/realms/$REALM"
echo ""

# Vérifier la configuration Gateway
echo "   Vérification des logs du Gateway..."
if grep -q "localAuthBypass: false" /tmp/gateway-production.log; then
    echo -e "   ${GREEN}✓${NC} Authentification JWT activée sur le Gateway"
else
    echo -e "   ${RED}✗${NC} Configuration du Gateway incorrecte"
fi

if grep -q "keycloakJwtDecoder" /tmp/gateway-production.log 2>/dev/null; then
    echo -e "   ${GREEN}✓${NC} JWT Decoder Keycloak configuré"
fi

echo ""
echo "════════════════════════════════════════════════════════════════"
echo -e "${GREEN}✓ Tests d'authentification terminés${NC}"
echo "════════════════════════════════════════════════════════════════"
echo ""
echo "🌐 Pour tester manuellement:"
echo ""
echo "1. Ouvrir http://localhost:4200 dans le navigateur"
echo ""
echo "2. CRÉATION DE COMPTE:"
echo "   • Cliquer sur 'S'inscrire' ou 'Register'"
echo "   • Remplir le formulaire:"
echo "     - Prénom, Nom"
echo "     - Email (sera le username)"
echo "     - Mot de passe"
echo "   • Soumettre"
echo "   • Keycloak redirige vers l'application avec un code"
echo "   • Le frontend échange le code contre un access_token"
echo "   • Le frontend appelle /api/v1/accounts/register avec le JWT"
echo "   • Le compte est créé dans la base de données"
echo ""
echo "3. CONNEXION:"
echo "   • Cliquer sur 'Se connecter' ou 'Login'"
echo "   • Entrer email et mot de passe"
echo "   • Keycloak authentifie et redirige avec un code"
echo "   • Le frontend échange le code contre un access_token"
echo "   • Le frontend stocke le token dans sessionStorage"
echo "   • Toutes les requêtes API incluent le token dans Authorization header"
echo ""
echo "4. VÉRIFICATION:"
echo "   • Une fois connecté, le frontend appelle /api/v1/accounts/me"
echo "   • Le Gateway valide le JWT avec Keycloak JWKS"
echo "   • Le backend extrait l'identité du JWT"
echo "   • Les données utilisateur sont retournées"
echo ""
echo "════════════════════════════════════════════════════════════════"
echo ""
echo "📊 URLs utiles:"
echo "   • Frontend: http://localhost:4200"
echo "   • Keycloak Admin: http://localhost:9090/admin (admin/admin)"
echo "   • Gateway Health: http://localhost:8080/actuator/health"
echo ""
