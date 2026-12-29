#!/bin/bash
# Démarrage local de l'API Gateway

# Set Java 21
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home
export PATH=$JAVA_HOME/bin:/opt/homebrew/opt/postgresql@16/bin:$PATH

export SPRING_PROFILES_ACTIVE=local
export SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_ISSUER_URI=http://localhost:9090/realms/ard-al-khair
export SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI=http://localhost:9090/realms/ard-al-khair/protocol/openid-connect/certs
export EUREKA_URL=http://discovery-client:local-eureka@localhost:8761/eureka/
export GATEWAY_LOCAL_AUTH_BYPASS=false
export GATEWAY_RESPONSE_TIMEOUT=30s
export GATEWAY_ACCESS_URI=http://127.0.0.1:8081
export GATEWAY_PARCEL_URI=http://127.0.0.1:8082
export GATEWAY_SENSOR_URI=http://127.0.0.1:8083
export GATEWAY_IRRIGATION_URI=http://127.0.0.1:8084
export GATEWAY_DASHBOARD_URI=http://127.0.0.1:8085
export GATEWAY_NOTIFICATION_URI=http://127.0.0.1:8086
export GATEWAY_DISEASE_URI=http://127.0.0.1:8087
export GATEWAY_HISTORY_URI=http://127.0.0.1:8088

cd services/api-gateway
mvn spring-boot:run
