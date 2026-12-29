#!/bin/bash
# Script d'initialisation des bases de données PostgreSQL locales

export PATH="/opt/homebrew/opt/postgresql@16/bin:$PATH"

echo "🔧 Initialisation des bases de données PostgreSQL..."

# Créer les bases de données
psql postgres -c "CREATE DATABASE ard_access_db;" 2>&1 || echo "⚠️  ard_access_db existe déjà"
psql postgres -c "CREATE DATABASE ard_parcel_db;" 2>&1 || echo "⚠️  ard_parcel_db existe déjà"
psql postgres -c "CREATE DATABASE ard_irrigation_db;" 2>&1 || echo "⚠️  ard_irrigation_db existe déjà"

# Créer les utilisateurs avec mots de passe
psql postgres -c "CREATE USER ard_access_user WITH PASSWORD 'replace-local-access-db';" 2>&1 || echo "⚠️  ard_access_user existe déjà"
psql postgres -c "CREATE USER ard_parcel_user WITH PASSWORD 'replace-local-parcel-db';" 2>&1 || echo "⚠️  ard_parcel_user existe déjà"
psql postgres -c "CREATE USER ard_irrigation_user WITH PASSWORD 'replace-local-irrigation-db';" 2>&1 || echo "⚠️  ard_irrigation_user existe déjà"

# Accorder tous les privilèges
psql postgres -c "GRANT ALL PRIVILEGES ON DATABASE ard_access_db TO ard_access_user;"
psql postgres -c "GRANT ALL PRIVILEGES ON DATABASE ard_parcel_db TO ard_parcel_user;"
psql postgres -c "GRANT ALL PRIVILEGES ON DATABASE ard_irrigation_db TO ard_irrigation_user;"

# Accorder les privilèges sur le schéma public (nécessaire pour PostgreSQL 15+)
psql ard_access_db -c "GRANT ALL ON SCHEMA public TO ard_access_user;"
psql ard_parcel_db -c "GRANT ALL ON SCHEMA public TO ard_parcel_user;"
psql ard_irrigation_db -c "GRANT ALL ON SCHEMA public TO ard_irrigation_user;"

# Permettre la création de tables
psql ard_access_db -c "GRANT CREATE ON SCHEMA public TO ard_access_user;"
psql ard_parcel_db -c "GRANT CREATE ON SCHEMA public TO ard_parcel_user;"
psql ard_irrigation_db -c "GRANT CREATE ON SCHEMA public TO ard_irrigation_user;"

echo "✅ Bases de données PostgreSQL initialisées avec succès!"
echo ""
echo "📊 Bases créées:"
echo "  - ard_access_db (utilisateur: ard_access_user)"
echo "  - ard_parcel_db (utilisateur: ard_parcel_user)"
echo "  - ard_irrigation_db (utilisateur: ard_irrigation_user)"
