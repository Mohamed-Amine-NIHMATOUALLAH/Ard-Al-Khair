\set ON_ERROR_STOP on
\getenv irrigation_password IRRIGATION_DB_PASSWORD

SELECT format('CREATE ROLE ard_irrigation_user LOGIN PASSWORD %L', :'irrigation_password')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'ard_irrigation_user')
\gexec

SELECT 'CREATE DATABASE ard_irrigation_db OWNER ard_irrigation_user'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'ard_irrigation_db')
\gexec

REVOKE CONNECT, TEMP ON DATABASE ard_irrigation_db FROM PUBLIC;
