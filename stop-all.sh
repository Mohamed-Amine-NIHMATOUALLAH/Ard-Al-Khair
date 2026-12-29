#!/bin/bash
# Script d'arrêt complet de l'application Ard Al Khair

echo "=========================================="
echo "🛑 Arrêt de Ard Al Khair"
echo "=========================================="
echo ""

# Couleurs
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

step() {
    echo -e "${YELLOW}▶${NC} $1"
}

success() {
    echo -e "${GREEN}✓${NC} $1"
}

# 1. Arrêter le frontend
step "Arrêt du frontend Angular..."
if lsof -ti:4200 > /dev/null 2>&1; then
    lsof -ti:4200 | xargs kill -9 2>/dev/null
    success "Frontend arrêté"
else
    echo "   Frontend non actif"
fi

# 2. Arrêter les microservices backend
step "Arrêt des microservices backend..."
for port in 8080 8081 8082 8084; do
    if lsof -ti:$port > /dev/null 2>&1; then
        lsof -ti:$port | xargs kill -9 2>/dev/null
        echo "   Service sur le port $port arrêté"
    fi
done
success "Microservices backend arrêtés"

# 3. Arrêter Discovery Server
step "Arrêt du Discovery Server..."
if lsof -ti:8761 > /dev/null 2>&1; then
    lsof -ti:8761 | xargs kill -9 2>/dev/null
    success "Discovery Server arrêté"
else
    echo "   Discovery Server non actif"
fi

# 4. Arrêter Keycloak
step "Arrêt de Keycloak..."
if lsof -ti:9090 > /dev/null 2>&1; then
    lsof -ti:9090 | xargs kill -9 2>/dev/null
    success "Keycloak arrêté"
else
    echo "   Keycloak non actif"
fi

pkill -f "keycloak" 2>/dev/null || true

# 5. Option : Arrêter PostgreSQL et RabbitMQ (commenté par défaut)
# Décommentez si vous voulez aussi arrêter l'infrastructure

# step "Arrêt de PostgreSQL et RabbitMQ..."
# brew services stop postgresql@16
# brew services stop rabbitmq
# success "Infrastructure arrêtée"

echo ""
echo "=========================================="
echo -e "${GREEN}✓ Tous les services sont arrêtés${NC}"
echo "=========================================="
echo ""
echo "Note : PostgreSQL et RabbitMQ sont toujours actifs."
echo "Pour les arrêter également :"
echo "  brew services stop postgresql@16"
echo "  brew services stop rabbitmq"
echo ""
