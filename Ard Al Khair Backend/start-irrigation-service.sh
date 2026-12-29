#!/bin/bash
# Démarrage local d'Irrigation Service

# Set Java 21
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home
export PATH=$JAVA_HOME/bin:/opt/homebrew/opt/postgresql@16/bin:$PATH

export SPRING_PROFILES_ACTIVE=local
export EUREKA_URL=http://discovery-client:local-eureka@localhost:8761/eureka/
export SPRING_CLOUD_CONFIG_ENABLED=false
export IRRIGATION_DB_URL=jdbc:postgresql://localhost:5432/ard_irrigation_db
export IRRIGATION_DB_USER=ard_irrigation_user
export IRRIGATION_DB_PASSWORD=replace-local-irrigation-db
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/ard_irrigation_db
export SPRING_DATASOURCE_USERNAME=ard_irrigation_user
export SPRING_DATASOURCE_PASSWORD=replace-local-irrigation-db
export SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI=http://localhost:9090/realms/ard-al-khair
export SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI=http://localhost:9090/realms/ard-al-khair/protocol/openid-connect/certs
export RABBITMQ_HOST=localhost
export RABBITMQ_PORT=5672
export RABBITMQ_USER=ard_irrigation
export RABBITMQ_PASSWORD=local-rabbit-pass
export RABBITMQ_VHOST=/ard-irrigation
export PARCEL_SERVICE_URL=http://127.0.0.1:8082
export ARD_IRRIGATION_SENSOR_SERVICE_URL=http://127.0.0.1:8083
export IRRIGATION_RESULTS_QUEUE=irrigation.engine.results

cd services/irrigation-service
mvn -Pspring-cloud spring-boot:run
