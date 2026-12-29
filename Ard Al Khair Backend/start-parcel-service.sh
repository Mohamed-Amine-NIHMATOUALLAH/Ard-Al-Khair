#!/bin/bash
# Démarrage local de Parcel Service

# Set Java 21
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home
export PATH=$JAVA_HOME/bin:/opt/homebrew/opt/postgresql@16/bin:$PATH

export SPRING_PROFILES_ACTIVE=local
export EUREKA_URL=http://discovery-client:local-eureka@localhost:8761/eureka/
export SPRING_CLOUD_CONFIG_ENABLED=false
export PARCEL_DB_URL=jdbc:postgresql://localhost:5432/ard_parcel_db
export PARCEL_DB_USER=ard_parcel_user
export PARCEL_DB_PASSWORD=replace-local-parcel-db
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/ard_parcel_db
export SPRING_DATASOURCE_USERNAME=ard_parcel_user
export SPRING_DATASOURCE_PASSWORD=replace-local-parcel-db
export SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI=http://localhost:9090/realms/ard-al-khair
export SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI=http://localhost:9090/realms/ard-al-khair/protocol/openid-connect/certs

cd services/parcel-service
mvn -Pspring-cloud spring-boot:run
