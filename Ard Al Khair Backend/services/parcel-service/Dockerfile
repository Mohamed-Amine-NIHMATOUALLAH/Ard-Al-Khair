FROM eclipse-temurin:21.0.13.1_2-jdk-noble AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
# The root reactor declares every service module. Keep the complete reactor
# model in the build context, while -pl below still compiles only Parcel
# Service (and its required reactor parents).
COPY services services
ARG PARCEL_MAVEN_PROFILE=
RUN if [ -n "$PARCEL_MAVEN_PROFILE" ]; then set -- "-P$PARCEL_MAVEN_PROFILE"; fi \
    && sh ./mvnw -B -ntp -pl services/parcel-service -am -DskipTests "$@" package

FROM eclipse-temurin:21.0.13.1_2-jre-noble
WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/services/parcel-service/target/parcel-service-0.1.0.jar app.jar
# The Compose healthcheck uses wget. Keep the runtime image minimal while
# ensuring the declared healthcheck executable exists.
USER root
RUN apt-get update \
    && apt-get install -y --no-install-recommends wget \
    && rm -rf /var/lib/apt/lists/*
USER 10001:10001
EXPOSE 8082
ENTRYPOINT ["java", "-Duser.timezone=UTC", "-jar", "/app/app.jar"]
