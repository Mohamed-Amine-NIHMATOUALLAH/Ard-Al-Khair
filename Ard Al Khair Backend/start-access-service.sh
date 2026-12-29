#!/bin/bash
# Démarrage local d'Access Service avec Keycloak local

# Set Java 21
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home
export PATH=$JAVA_HOME/bin:/opt/homebrew/opt/postgresql@16/bin:$PATH

export SPRING_PROFILES_ACTIVE=local
export EUREKA_URL=http://discovery-client:local-eureka@localhost:8761/eureka/
export SPRING_CLOUD_CONFIG_ENABLED=false
export ACCESS_DB_URL=jdbc:postgresql://localhost:5432/ard_access_db
export ACCESS_DB_USER=ard_access_user
export ACCESS_DB_PASSWORD=replace-local-access-db
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/ard_access_db
export SPRING_DATASOURCE_USERNAME=ard_access_user
export SPRING_DATASOURCE_PASSWORD=replace-local-access-db
export SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI=http://localhost:9090/realms/ard-al-khair
export SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI=http://localhost:9090/realms/ard-al-khair/protocol/openid-connect/certs
export ACCESS_KEYCLOAK_URL=http://localhost:9090
export ACCESS_KEYCLOAK_SERVER_URL=http://localhost:9090
export ACCESS_KEYCLOAK_CLIENT_SECRET=acy7Cpo0kfT3I4iRoHOtJMc2cdkid1sO5TS1Kp9LidC2J6QIqmUWUzvi0ZVyHlmAN7hYMq8HvS1eXxoWQTBAOG
export ACCESS_REQUIRE_REGISTRATION_EMAIL_VERIFICATION=false

cd services/access-service
mvn -Pspring-cloud spring-boot:run
