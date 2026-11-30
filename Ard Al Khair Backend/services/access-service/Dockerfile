FROM eclipse-temurin:21.0.13.1_2-jdk-noble AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY services/access-service services/access-service
RUN sh ./mvnw -B -ntp -pl services/access-service -am -DskipTests package

FROM eclipse-temurin:21.0.13.1_2-jre-noble
WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/services/access-service/target/access-service-0.1.0.jar app.jar
USER 10001:10001
EXPOSE 8081
ENTRYPOINT ["java", "-Duser.timezone=UTC", "-jar", "/app/app.jar"]
