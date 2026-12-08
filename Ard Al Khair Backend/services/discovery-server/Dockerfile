FROM eclipse-temurin:21.0.13.1_2-jdk-noble AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY services services
RUN sh ./mvnw -B -ntp -pl services/discovery-server -am -DskipTests package

FROM eclipse-temurin:21.0.13.1_2-jre-noble
WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/services/discovery-server/target/discovery-server-0.1.0.jar app.jar
RUN apt-get update \
    && apt-get install -y --no-install-recommends wget \
    && rm -rf /var/lib/apt/lists/*
USER 10001:10001
EXPOSE 8761
ENTRYPOINT ["java", "-Duser.timezone=UTC", "-jar", "/app/app.jar"]
