#!/bin/bash
# Création d'un utilisateur de test dans Keycloak

set -e

GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

KEYCLOAK_URL="http://localhost:9090"
REALM="ard-al-khair"
ADMIN_USER="admin"
ADMIN_PASS="admin"

echo "════════════════════════════════════════════════════════════════"
echo "👤 Création d'un Utilisateur de Test dans Keycloak"
echo "════════════════════════════════════════════════════════════════"
echo ""

# Demander les informations de l'utilisateur
echo -e "${BLUE}Informations de l'utilisateur de test:${NC}"
read -p "Prénom: " FIRST_NAME
read -p "Nom: " LAST_NAME
read -p "Email: " EMAIL
read -sp "Mot de passe: " PASSWORD
echo ""
echo ""

# Générer un username depuis l'email
USERNAME="${EMAIL%%@*}"

echo -e "${BLUE}1. Connexion à l'API Admin de Keycloak${NC}"

# Obtenir un token admin
ADMIN_TOKEN_RESPONSE=$(curl -s -X POST \
  "$KEYCLOAK_URL/realms/master/protocol/openid-connect/token" \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=password" \
  -d "client_id=admin-cli" \
  -d "username=$ADMIN_USER" \
  -d "password=$ADMIN_PASS")

ADMIN_TOKEN=$(echo "$ADMIN_TOKEN_RESPONSE" | jq -r '.access_token // empty' 2>/dev/null)

if [ -z "$ADMIN_TOKEN" ] || [ "$ADMIN_TOKEN" == "null" ]; then
    echo -e "   ${RED}✗${NC} Échec de l'authentification admin"
    echo "   Vérifiez les credentials admin (défaut: admin/admin)"
    exit 1
fi

echo -e "   ${GREEN}✓${NC} Token admin obtenu"

echo ""
echo -e "${BLUE}2. Création de l'utilisateur${NC}"

# Créer l'utilisateur
USER_DATA=$(cat <<EOF
{
  "username": "$USERNAME",
  "email": "$EMAIL",
  "firstName": "$FIRST_NAME",
  "lastName": "$LAST_NAME",
  "enabled": true,
  "emailVerified": true,
  "credentials": [{
    "type": "password",
    "value": "$PASSWORD",
    "temporary": false
  }]
}
EOF
)

CREATE_RESPONSE=$(curl -s -w "\nHTTP_STATUS:%{http_code}" -X POST \
  "$KEYCLOAK_URL/admin/realms/$REALM/users" \
  -H "Authorization: Bearer $ADMIN_TOKEN" \
  -H "Content-Type: application/json" \
  -d "$USER_DATA")

HTTP_STATUS=$(echo "$CREATE_RESPONSE" | grep "HTTP_STATUS" | cut -d':' -f2)

if [ "$HTTP_STATUS" == "201" ]; then
    echo -e "   ${GREEN}✓${NC} Utilisateur créé avec succès !"
elif [ "$HTTP_STATUS" == "409" ]; then
    echo -e "   ${YELLOW}⚠${NC}  L'utilisateur existe déjà"
else
    echo -e "   ${RED}✗${NC} Échec de la création (HTTP $HTTP_STATUS)"
    BODY=$(echo "$CREATE_RESPONSE" | sed '/HTTP_STATUS/d')
    echo "   Réponse: $BODY"
    exit 1
fi

echo ""
echo -e "${BLUE}3. Récupération de l'utilisateur créé${NC}"

# Chercher l'utilisateur pour vérifier
USERS_RESPONSE=$(curl -s -X GET \
  "$KEYCLOAK_URL/admin/realms/$REALM/users?username=$USERNAME&exact=true" \
  -H "Authorization: Bearer $ADMIN_TOKEN")

USER_ID=$(echo "$USERS_RESPONSE" | jq -r '.[0].id // empty' 2>/dev/null)

if [ -n "$USER_ID" ] && [ "$USER_ID" != "null" ]; then
    echo -e "   ${GREEN}✓${NC} Utilisateur trouvé"
    echo "   ID: $USER_ID"
    echo "   Username: $USERNAME"
    echo "   Email: $EMAIL"
    echo "   Nom: $FIRST_NAME $LAST_NAME"
else
    echo -e "   ${RED}✗${NC} Utilisateur non trouvé après création"
    exit 1
fi

echo ""
echo "════════════════════════════════════════════════════════════════"
echo -e "${GREEN}✓ Utilisateur de test créé !${NC}"
echo "════════════════════════════════════════════════════════════════"
echo ""
echo "📋 Credentials:"
echo "   Username: $USERNAME"
echo "   Email: $EMAIL"
echo "   Password: [masqué]"
echo ""
echo "🧪 Pour tester la connexion:"
echo "   ./test-manual-login.sh"
echo ""
echo "🌐 Ou via le navigateur:"
echo "   http://localhost:4200"
echo ""
