FROM eclipse-temurin:21.0.13.1_2-jdk-noble AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY services/access-service services/access-service
COPY services/parcel-service services/parcel-service
COPY services/sensor-service services/sensor-service
RUN sh ./mvnw -B -ntp -pl services/sensor-service -am -DskipTests package
FROM eclipse-temurin:21.0.13.1_2-jre-noble
WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/services/sensor-service/target/sensor-service-0.1.0.jar app.jar
USER 10001:10001
EXPOSE 8083
ENTRYPOINT ["java", "-Duser.timezone=UTC", "-jar", "/app/app.jar"]
