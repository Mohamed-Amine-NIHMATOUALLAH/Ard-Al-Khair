#!/bin/bash
# Script pour activer les comptes EN_ATTENTE

export PATH=/opt/homebrew/opt/postgresql@16/bin:$PATH

GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m'

echo "════════════════════════════════════════════════════════════════"
echo "🔓 Activation des Comptes EN_ATTENTE"
echo "════════════════════════════════════════════════════════════════"
echo ""

# Vérifier s'il y a des comptes EN_ATTENTE
PENDING_COUNT=$(psql -h localhost -U ard_access_user -d ard_access_db -t -c "SELECT COUNT(*) FROM access_account WHERE statut = 'EN_ATTENTE';" 2>/dev/null | tr -d ' ')

if [ "$PENDING_COUNT" == "0" ]; then
    echo -e "${GREEN}✓${NC} Aucun compte EN_ATTENTE à activer"
    echo ""
    exit 0
fi

echo -e "${YELLOW}📋 Comptes EN_ATTENTE trouvés: $PENDING_COUNT${NC}"
echo ""

# Afficher les comptes EN_ATTENTE
echo "Détails des comptes:"
psql -h localhost -U ard_access_user -d ard_access_db -c "SELECT keycloak_id, role, prenom, nom, created_at FROM access_account WHERE statut = 'EN_ATTENTE' ORDER BY created_at DESC;" 2>/dev/null

echo ""
read -p "Voulez-vous activer ces comptes ? (o/N) " -n 1 -r
echo ""

if [[ $REPLY =~ ^[Oo]$ ]]; then
    # Activer les comptes
    psql -h localhost -U ard_access_user -d ard_access_db -c "UPDATE access_account SET statut = 'ACTIF' WHERE statut = 'EN_ATTENTE';" 2>/dev/null
    
    echo ""
    echo -e "${GREEN}✓ Comptes activés avec succès !${NC}"
    echo ""
    
    # Afficher les comptes activés
    echo "Comptes maintenant ACTIF:"
    psql -h localhost -U ard_access_user -d ard_access_db -c "SELECT keycloak_id, role, statut, prenom, nom FROM access_account WHERE statut = 'ACTIF' ORDER BY created_at DESC;" 2>/dev/null
else
    echo ""
    echo "Activation annulée."
fi

echo ""
echo "════════════════════════════════════════════════════════════════"
