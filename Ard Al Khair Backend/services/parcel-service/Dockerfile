FROM eclipse-temurin:21.0.13.1_2-jdk-noble AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY services/access-service services/access-service
COPY services/parcel-service services/parcel-service
RUN sh ./mvnw -B -ntp -pl services/parcel-service -am -DskipTests package

FROM eclipse-temurin:21.0.13.1_2-jre-noble
WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/services/parcel-service/target/parcel-service-0.1.0.jar app.jar
USER 10001:10001
EXPOSE 8082
ENTRYPOINT ["java", "-Duser.timezone=UTC", "-jar", "/app/app.jar"]
