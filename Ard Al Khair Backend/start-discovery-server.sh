#!/bin/bash
# Démarrage local du Discovery Server (Eureka)

# Set Java 21
export JAVA_HOME=/Library/Java/JavaVirtualMachines/jdk-21.jdk/Contents/Home
export PATH=$JAVA_HOME/bin:/opt/homebrew/opt/postgresql@16/bin:$PATH

export SPRING_PROFILES_ACTIVE=local
export SERVER_PORT=8761
export EUREKA_USERNAME=discovery-client
export EUREKA_PASSWORD=local-eureka

cd services/discovery-server
mvn spring-boot:run
