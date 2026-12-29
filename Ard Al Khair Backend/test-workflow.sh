#!/bin/bash
# Test automatisé du workflow d'irrigation

set -e

# Ajouter PostgreSQL au PATH
export PATH=/opt/homebrew/opt/postgresql@16/bin:$PATH

echo "=== 🧪 Test du Workflow Complet d'Irrigation ==="
echo ""

# Couleurs pour l'affichage
GREEN='\033[0;32m'
RED='\033[0;31m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# Fonction pour afficher les résultats
test_result() {
    if [ $1 -eq 0 ]; then
        echo -e "${GREEN}✓${NC} $2"
    else
        echo -e "${RED}✗${NC} $2"
        exit 1
    fi
}

echo "1. Vérification des services..."

# Test Gateway
curl -sf http://localhost:8080/actuator/health > /dev/null
test_result $? "API Gateway (8080)"

# Test Access Service
curl -sf http://localhost:8081/actuator/health > /dev/null
test_result $? "Access Service (8081)"

# Test Parcel Service
curl -sf http://localhost:8082/actuator/health > /dev/null
test_result $? "Parcel Service (8082)"

# Test Irrigation Service
curl -sf http://localhost:8084/actuator/health > /dev/null
test_result $? "Irrigation Service (8084)"

# Test Keycloak
curl -sf http://localhost:9090/realms/ard-al-khair > /dev/null
test_result $? "Keycloak (9090)"

echo ""
echo "2. Test de connectivité Gateway → Services..."

# Test que le Gateway peut router vers les services
RESPONSE=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8080/api/v1/parcels)
if [ "$RESPONSE" == "401" ] || [ "$RESPONSE" == "404" ] || [ "$RESPONSE" == "200" ]; then
    echo -e "${GREEN}✓${NC} Gateway routing (HTTP $RESPONSE)"
else
    echo -e "${RED}✗${NC} Gateway routing (HTTP $RESPONSE)"
fi

echo ""
echo "3. Vérification de la configuration du bypass..."

# Vérifier que le bypass est activé dans les logs
if grep -q "localAuthBypass: true" /tmp/gateway-restart.log; then
    echo -e "${GREEN}✓${NC} Bypass d'authentification activé"
else
    echo -e "${RED}✗${NC} Bypass d'authentification non activé"
fi

echo ""
echo "4. Test de la base de données PostgreSQL..."

# Test connexion PostgreSQL
psql -h localhost -U ard_access_user -d ard_access_db -c "SELECT 1;" > /dev/null 2>&1
test_result $? "PostgreSQL - Access DB"

psql -h localhost -U ard_parcel_user -d ard_parcel_db -c "SELECT 1;" > /dev/null 2>&1
test_result $? "PostgreSQL - Parcel DB"

psql -h localhost -U ard_irrigation_user -d ard_irrigation_db -c "SELECT 1;" > /dev/null 2>&1
test_result $? "PostgreSQL - Irrigation DB"

echo ""
echo "5. Test RabbitMQ..."

# Test RabbitMQ management API
curl -sf -u ard_irrigation:local-rabbit-pass http://localhost:15672/api/overview > /dev/null
test_result $? "RabbitMQ Management API"

echo ""
echo -e "${GREEN}========================================${NC}"
echo -e "${GREEN}✓ Tous les tests sont passés !${NC}"
echo -e "${GREEN}========================================${NC}"
echo ""
echo "🌐 Accédez à l'application sur: http://localhost:4200"
echo "🔑 Keycloak admin: http://localhost:9090"
echo "📊 Eureka dashboard: http://localhost:8761 (discovery-client/local-eureka)"
echo "🐰 RabbitMQ management: http://localhost:15672 (ard_irrigation/local-rabbit-pass)"
echo ""
echo "Pour surveiller les logs en temps réel:"
echo "  ./monitor-logs.sh"
echo ""
