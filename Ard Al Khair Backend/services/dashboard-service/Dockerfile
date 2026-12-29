FROM eclipse-temurin:21.0.13.1_2-jdk-noble AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY services services
ARG DASHBOARD_MAVEN_PROFILE=
RUN if [ -n "$DASHBOARD_MAVEN_PROFILE" ]; then set -- "-P$DASHBOARD_MAVEN_PROFILE"; fi \
    && sh ./mvnw -B -ntp -pl services/dashboard-service -am -DskipTests "$@" package

FROM eclipse-temurin:21.0.13.1_2-jre-noble
WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/services/dashboard-service/target/dashboard-service-0.1.0.jar app.jar
USER root
RUN apt-get update \
    && apt-get install -y --no-install-recommends wget \
    && rm -rf /var/lib/apt/lists/*
USER 10001:10001
EXPOSE 8084
ENTRYPOINT ["java", "-Duser.timezone=UTC", "-jar", "/app/app.jar"]
