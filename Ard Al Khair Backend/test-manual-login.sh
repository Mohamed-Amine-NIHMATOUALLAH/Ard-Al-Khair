#!/bin/bash
# Test manuel de connexion avec Keycloak via Direct Access Grant (pour tests uniquement)

set -e

GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

KEYCLOAK_URL="http://localhost:9090"
REALM="ard-al-khair"
CLIENT_ID="ard-frontend"
GATEWAY_URL="http://localhost:8080"

echo "════════════════════════════════════════════════════════════════"
echo "🧪 Test Manuel de Connexion Keycloak"
echo "════════════════════════════════════════════════════════════════"
echo ""

# Demander les credentials
echo -e "${BLUE}Credentials de test:${NC}"
read -p "Email/Username: " USERNAME
read -sp "Password: " PASSWORD
echo ""
echo ""

echo -e "${BLUE}1. Test de connexion à Keycloak${NC}"

# Tenter de se connecter via Direct Access Grant (Resource Owner Password Credentials)
# Note: Ce flow doit être activé dans Keycloak pour le client ard-frontend
echo "   Tentative d'obtention d'un access token..."

TOKEN_RESPONSE=$(curl -s -X POST \
  "$KEYCLOAK_URL/realms/$REALM/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=$CLIENT_ID" \
  -d "username=$USERNAME" \
  -d "password=$PASSWORD" \
  -d "scope=openid profile email")

# Vérifier si on a reçu un access_token
ACCESS_TOKEN=$(echo "$TOKEN_RESPONSE" | jq -r '.access_token // empty' 2>/dev/null)

if [ -z "$ACCESS_TOKEN" ] || [ "$ACCESS_TOKEN" == "null" ]; then
    echo -e "   ${RED}✗${NC} Échec de l'authentification"
    echo ""
    echo "Réponse de Keycloak:"
    echo "$TOKEN_RESPONSE" | jq . 2>/dev/null || echo "$TOKEN_RESPONSE"
    echo ""
    echo -e "${YELLOW}Note:${NC} Le flow 'Direct Access Grant' doit être activé dans Keycloak"
    echo "      pour le client 'ard-frontend' pour que ce test fonctionne."
    echo ""
    echo "Alternative: Utiliser le navigateur pour tester le flow complet."
    exit 1
fi

echo -e "   ${GREEN}✓${NC} Access token obtenu !"
echo ""

# Décoder le JWT pour afficher les claims
echo -e "${BLUE}2. Contenu du JWT:${NC}"
JWT_PAYLOAD=$(echo "$ACCESS_TOKEN" | cut -d'.' -f2 | base64 -d 2>/dev/null || echo "$ACCESS_TOKEN" | cut -d'.' -f2 | base64 -D 2>/dev/null)
echo "$JWT_PAYLOAD" | jq '{sub, email, preferred_username, name, given_name, family_name, realm_access, exp}' 2>/dev/null
echo ""

# Tester l'accès au Gateway avec le token
echo -e "${BLUE}3. Test d'accès à l'API Gateway avec le token${NC}"

echo "   Test 1: GET /api/v1/accounts/me"
ME_RESPONSE=$(curl -s -w "\nHTTP_STATUS:%{http_code}" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  "$GATEWAY_URL/api/v1/accounts/me")

HTTP_STATUS=$(echo "$ME_RESPONSE" | grep "HTTP_STATUS" | cut -d':' -f2)
BODY=$(echo "$ME_RESPONSE" | sed '/HTTP_STATUS/d')

if [ "$HTTP_STATUS" == "200" ]; then
    echo -e "   ${GREEN}✓${NC} Accès autorisé (HTTP 200)"
    echo "   Réponse:"
    echo "$BODY" | jq . 2>/dev/null || echo "$BODY"
elif [ "$HTTP_STATUS" == "404" ]; then
    echo -e "   ${YELLOW}⚠${NC}  Utilisateur non trouvé (HTTP 404)"
    echo "   L'authentification fonctionne, mais l'utilisateur n'est pas encore enregistré"
    echo "   dans la base de données de l'application."
    echo ""
    echo "   Test 2: POST /api/v1/accounts/register (inscription)"
    REG_RESPONSE=$(curl -s -w "\nHTTP_STATUS:%{http_code}" \
      -X POST \
      -H "Authorization: Bearer $ACCESS_TOKEN" \
      "$GATEWAY_URL/api/v1/accounts/register")
    
    REG_STATUS=$(echo "$REG_RESPONSE" | grep "HTTP_STATUS" | cut -d':' -f2)
    REG_BODY=$(echo "$REG_RESPONSE" | sed '/HTTP_STATUS/d')
    
    if [ "$REG_STATUS" == "200" ]; then
        echo -e "   ${GREEN}✓${NC} Inscription réussie (HTTP 200)"
        echo "   Réponse:"
        echo "$REG_BODY" | jq . 2>/dev/null || echo "$REG_BODY"
        
        echo ""
        echo "   Test 3: GET /api/v1/accounts/me (après inscription)"
        ME_RESPONSE2=$(curl -s -w "\nHTTP_STATUS:%{http_code}" \
          -H "Authorization: Bearer $ACCESS_TOKEN" \
          "$GATEWAY_URL/api/v1/accounts/me")
        
        ME_STATUS2=$(echo "$ME_RESPONSE2" | grep "HTTP_STATUS" | cut -d':' -f2)
        ME_BODY2=$(echo "$ME_RESPONSE2" | sed '/HTTP_STATUS/d')
        
        if [ "$ME_STATUS2" == "200" ]; then
            echo -e "   ${GREEN}✓${NC} Profil utilisateur récupéré (HTTP 200)"
            echo "   Réponse:"
            echo "$ME_BODY2" | jq . 2>/dev/null || echo "$ME_BODY2"
        fi
    else
        echo -e "   ${RED}✗${NC} Échec de l'inscription (HTTP $REG_STATUS)"
        echo "   Réponse:"
        echo "$REG_BODY" | jq . 2>/dev/null || echo "$REG_BODY"
    fi
elif [ "$HTTP_STATUS" == "401" ]; then
    echo -e "   ${RED}✗${NC} Non autorisé (HTTP 401)"
    echo "   Le token JWT n'est pas valide ou n'est pas accepté par le Gateway"
    echo "   Réponse:"
    echo "$BODY"
elif [ "$HTTP_STATUS" == "403" ]; then
    echo -e "   ${RED}✗${NC} Accès interdit (HTTP 403)"
    echo "   Le token est valide mais l'utilisateur n'a pas les permissions"
    echo "   Réponse:"
    echo "$BODY"
else
    echo -e "   ${RED}✗${NC} Erreur inattendue (HTTP $HTTP_STATUS)"
    echo "   Réponse:"
    echo "$BODY"
fi

echo ""
echo "════════════════════════════════════════════════════════════════"
echo -e "${GREEN}✓ Test terminé${NC}"
echo "════════════════════════════════════════════════════════════════"
echo ""
echo "Le token est valide pendant quelques minutes."
echo "Vous pouvez le réutiliser pour tester d'autres endpoints:"
echo ""
echo "export TOKEN='$ACCESS_TOKEN'"
echo "curl -H \"Authorization: Bearer \$TOKEN\" $GATEWAY_URL/api/v1/accounts/me"
echo ""
