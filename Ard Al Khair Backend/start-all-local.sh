#!/bin/bash
# Script de démarrage complet de la stack Ard Al Khair en local (sans Docker)

echo "🚀 Démarrage de la stack Ard Al Khair - Mode Local"
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo ""

# Vérifier PostgreSQL
echo "📊 Vérification PostgreSQL..."
if brew services list | grep -q "postgresql@16.*started"; then
    echo "  ✓ PostgreSQL est déjà démarré"
else
    echo "  ⏳ Démarrage PostgreSQL..."
    brew services start postgresql@16
    sleep 3
fi

# Vérifier RabbitMQ
echo ""
echo "🐰 Vérification RabbitMQ..."
if brew services list | grep -q "rabbitmq.*started"; then
    echo "  ✓ RabbitMQ est déjà démarré"
else
    echo "  ⏳ Démarrage RabbitMQ..."
    brew services start rabbitmq
    sleep 5
fi

# Vérifier Keycloak
echo ""
echo "🔐 Vérification Keycloak..."
if lsof -i :9090 > /dev/null 2>&1; then
    echo "  ✓ Keycloak est déjà démarré sur le port 9090"
else
    echo "  ⚠️  Keycloak n'est pas démarré"
    echo "  Lancez manuellement:"
    echo "    cd /Volumes/DQ1/keycloak/keycloak-26.8.2"
    echo "    ./bin/kc.sh start-dev --http-port=9090 --import-realm &"
fi

echo ""
echo "✅ Infrastructure prête !"
echo ""
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo "🌐 Services disponibles :"
echo "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━"
echo "  Keycloak:          http://localhost:9090"
echo "  RabbitMQ UI:       http://localhost:15672 (ard_irrigation/local-rabbit-pass)"
echo "  API Gateway:       http://localhost:8080"
echo "  Access Service:    http://localhost:8081"
echo "  Parcel Service:    http://localhost:8082"
echo "  Irrigation Service: http://localhost:8084"
echo "  Frontend Angular:   http://localhost:4200"
echo ""
echo "📝 Pour démarrer les services Spring Boot, exécutez dans des terminaux séparés :"
echo "  ./start-discovery-server.sh  # ⚠️ IMPORTANT : Démarrer en PREMIER"
echo "  ./start-access-service.sh"
echo "  ./start-parcel-service.sh"
echo "  ./start-irrigation-service.sh"
echo "  ./start-api-gateway.sh"
echo ""
echo "📝 Pour démarrer le frontend Angular :"
echo "  cd '../Ard Al Khair frontend' && npm start"
echo ""
