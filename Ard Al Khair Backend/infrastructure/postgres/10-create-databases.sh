#!/usr/bin/env bash
set -euo pipefail

psql --no-psqlrc --set=ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<'SQL'
\getenv access_password ACCESS_DB_PASSWORD
\getenv keycloak_password KEYCLOAK_DB_PASSWORD

CREATE ROLE ard_access_user LOGIN PASSWORD :'access_password';
CREATE ROLE keycloak_user LOGIN PASSWORD :'keycloak_password';

CREATE DATABASE ard_access_db OWNER ard_access_user;
REVOKE CONNECT, TEMP ON DATABASE ard_access_db FROM PUBLIC;

CREATE DATABASE keycloak_db OWNER keycloak_user;
REVOKE CONNECT, TEMP ON DATABASE keycloak_db FROM PUBLIC;

REVOKE CONNECT ON DATABASE postgres FROM PUBLIC;
REVOKE CONNECT ON DATABASE template1 FROM PUBLIC;
SQL
