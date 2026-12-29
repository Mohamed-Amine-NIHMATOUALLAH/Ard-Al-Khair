#!/usr/bin/env bash
set -euo pipefail

psql --no-psqlrc --set=ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<'SQL'
\getenv access_password ACCESS_DB_PASSWORD
\getenv keycloak_password KEYCLOAK_DB_PASSWORD
\getenv parcel_password PARCEL_DB_PASSWORD
\getenv sensor_password SENSOR_DB_PASSWORD
\getenv notification_password NOTIFICATION_DB_PASSWORD
\getenv disease_password DISEASE_DB_PASSWORD
\getenv history_password HISTORY_DB_PASSWORD

CREATE ROLE ard_access_user LOGIN PASSWORD :'access_password';
CREATE ROLE keycloak_user LOGIN PASSWORD :'keycloak_password';
CREATE ROLE ard_parcel_user LOGIN PASSWORD :'parcel_password';
CREATE ROLE ard_sensor_user LOGIN PASSWORD :'sensor_password';
CREATE ROLE notification_user LOGIN PASSWORD :'notification_password';
CREATE ROLE ard_disease_user LOGIN PASSWORD :'disease_password';
CREATE ROLE ard_history_user LOGIN PASSWORD :'history_password';

CREATE DATABASE ard_access_db OWNER ard_access_user;
REVOKE CONNECT, TEMP ON DATABASE ard_access_db FROM PUBLIC;

CREATE DATABASE keycloak_db OWNER keycloak_user;
REVOKE CONNECT, TEMP ON DATABASE keycloak_db FROM PUBLIC;

CREATE DATABASE ard_parcel_db OWNER ard_parcel_user;
REVOKE CONNECT, TEMP ON DATABASE ard_parcel_db FROM PUBLIC;

CREATE DATABASE ard_sensor_db OWNER ard_sensor_user;
REVOKE CONNECT, TEMP ON DATABASE ard_sensor_db FROM PUBLIC;

CREATE DATABASE ard_notification_db OWNER notification_user;
REVOKE CONNECT, TEMP ON DATABASE ard_notification_db FROM PUBLIC;

CREATE DATABASE ard_disease_db OWNER ard_disease_user;
REVOKE CONNECT, TEMP ON DATABASE ard_disease_db FROM PUBLIC;

CREATE DATABASE ard_history_db OWNER ard_history_user;
REVOKE CONNECT, TEMP ON DATABASE ard_history_db FROM PUBLIC;


REVOKE CONNECT ON DATABASE postgres FROM PUBLIC;
REVOKE CONNECT ON DATABASE template1 FROM PUBLIC;
SQL
