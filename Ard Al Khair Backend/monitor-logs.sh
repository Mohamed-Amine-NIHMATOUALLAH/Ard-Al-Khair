#!/bin/bash
# Script de monitoring des logs pour tous les services

echo "=== 🔍 Monitoring des Services Ard Al Khair ==="
echo ""
echo "Services surveillés:"
echo "  • API Gateway (port 8080)"
echo "  • Access Service (port 8081)"
echo "  • Parcel Service (port 8082)"
echo "  • Irrigation Service (port 8084)"
echo ""
echo "Appuyez sur Ctrl+C pour arrêter"
echo "========================================"
echo ""

# Surveiller les logs du Gateway en temps réel
tail -f /tmp/gateway-restart.log | grep --line-buffered -E "(correlationId|ERROR|WARN|Security Configuration|bypass)" &
PID=$!

# Attendre Ctrl+C
trap "kill $PID 2>/dev/null; echo 'Monitoring arrêté'; exit" INT TERM

wait $PID
