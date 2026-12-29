#!/bin/bash
# Script de démarrage complet de l'application Ard Al Khair

set -e

echo "=========================================="
echo "🚀 Démarrage de Ard Al Khair"
echo "=========================================="
echo ""

# Couleurs
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
RED='\033[0;31m'
NC='\033[0m' # No Color

# Fonction pour afficher les étapes
step() {
    echo -e "${YELLOW}▶${NC} $1"
}

success() {
    echo -e "${GREEN}✓${NC} $1"
}

error() {
    echo -e "${RED}✗${NC} $1"
}

# 1. Vérifier PostgreSQL et RabbitMQ
step "Vérification de l'infrastructure..."

if ! brew services list | grep -q "postgresql@16.*started"; then
    step "Démarrage de PostgreSQL..."
    brew services start postgresql@16
    sleep 3
fi
success "PostgreSQL est démarré"

if ! brew services list | grep -q "rabbitmq.*started"; then
    step "Démarrage de RabbitMQ..."
    brew services start rabbitmq
    sleep 3
fi
success "RabbitMQ est démarré"

# 2. Démarrer Keycloak si pas déjà lancé
step "Vérification de Keycloak..."
if ! lsof -ti:9090 > /dev/null 2>&1; then
    step "Démarrage de Keycloak sur le port 9090..."
    nohup /Volumes/DQ1/keycloak/keycloak-26.8.2/bin/kc.sh start-dev --http-port=9090 > /tmp/keycloak.log 2>&1 &
    
    echo -n "   Attente du démarrage de Keycloak"
    for i in {1..30}; do
        if curl -sf http://localhost:9090/realms/ard-al-khair > /dev/null 2>&1; then
            echo ""
            success "Keycloak démarré"
            break
        fi
        echo -n "."
        sleep 2
    done
else
    success "Keycloak est déjà démarré"
fi

# 3. Démarrer Discovery Server
step "Démarrage du Discovery Server..."
if lsof -ti:8761 > /dev/null 2>&1; then
    echo "   Discovery Server déjà lancé, redémarrage..."
    lsof -ti:8761 | xargs kill -9 2>/dev/null || true
    sleep 2
fi

cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
nohup ./start-discovery-server.sh > /tmp/discovery-server.log 2>&1 &

echo -n "   Attente du démarrage du Discovery Server"
for i in {1..20}; do
    if curl -sf -u discovery-client:local-eureka http://localhost:8761/actuator/health > /dev/null 2>&1; then
        echo ""
        success "Discovery Server démarré"
        break
    fi
    echo -n "."
    sleep 1
done

# 4. Démarrer les microservices backend
step "Démarrage des microservices backend..."

services=(
    "8080:api-gateway:API Gateway"
    "8081:access-service:Access Service"
    "8082:parcel-service:Parcel Service"
    "8084:irrigation-service:Irrigation Service"
)

for service in "${services[@]}"; do
    IFS=':' read -r port script name <<< "$service"
    
    if lsof -ti:$port > /dev/null 2>&1; then
        echo "   $name déjà lancé sur le port $port, redémarrage..."
        lsof -ti:$port | xargs kill -9 2>/dev/null || true
        sleep 2
    fi
    
    echo -n "   Démarrage de $name"
    nohup ./start-$script.sh > /tmp/$script.log 2>&1 &
    
    # Attendre que le service démarre
    for i in {1..30}; do
        if curl -sf http://localhost:$port/actuator/health > /dev/null 2>&1; then
            echo ""
            success "$name démarré sur le port $port"
            break
        fi
        echo -n "."
        sleep 1
    done
done

# 5. Démarrer le frontend Angular
step "Démarrage du frontend Angular..."

if lsof -ti:4200 > /dev/null 2>&1; then
    echo "   Frontend déjà lancé sur le port 4200"
    success "Frontend Angular actif"
else
    cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair frontend"
    echo "   Lancement de npm start..."
    nohup npm start > /tmp/frontend.log 2>&1 &
    
    echo -n "   Attente du démarrage du frontend"
    for i in {1..40}; do
        if curl -sf http://localhost:4200 > /dev/null 2>&1; then
            echo ""
            success "Frontend Angular démarré sur le port 4200"
            break
        fi
        echo -n "."
        sleep 2
    done
fi

# 6. Vérification finale
echo ""
step "Vérification finale de tous les services..."
sleep 3

cd "/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend"
if ./test-workflow.sh > /tmp/test-results.log 2>&1; then
    echo ""
    echo "=========================================="
    echo -e "${GREEN}✓ Tous les services sont démarrés !${NC}"
    echo "=========================================="
    echo ""
    echo "🌐 Application : http://localhost:4200"
    echo "🔐 Keycloak    : http://localhost:9090"
    echo "🔑 API Gateway : http://localhost:8080"
    echo "📊 Eureka      : http://localhost:8761 (discovery-client/local-eureka)"
    echo "🐰 RabbitMQ    : http://localhost:15672 (ard_irrigation/local-rabbit-pass)"
    echo ""
    echo "📖 Guide de test : /Volumes/DQ1/Ard-Al-Khair/GUIDE-TEST-WORKFLOW.md"
    echo ""
    echo "Pour surveiller les logs :"
    echo "  cd '/Volumes/DQ1/Ard-Al-Khair/Ard Al Khair Backend' && ./monitor-logs.sh"
    echo ""
else
    echo ""
    echo "=========================================="
    error "Certains services ont échoué"
    echo "=========================================="
    echo ""
    echo "Vérifiez les logs dans /tmp/ :"
    echo "  - /tmp/keycloak.log"
    echo "  - /tmp/discovery-server.log"
    echo "  - /tmp/api-gateway.log"
    echo "  - /tmp/access-service.log"
    echo "  - /tmp/parcel-service.log"
    echo "  - /tmp/irrigation-service.log"
    echo "  - /tmp/frontend.log"
    echo "  - /tmp/test-results.log"
    echo ""
    exit 1
fi
