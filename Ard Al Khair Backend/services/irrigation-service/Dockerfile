FROM eclipse-temurin:21.0.13.1_2-jre-noble
WORKDIR /app
USER root
RUN apt-get update \
    && apt-get install -y --no-install-recommends wget \
    && rm -rf /var/lib/apt/lists/*
COPY --chown=10001:10001 target/irrigation-service-0.1.0.jar /app/app.jar
USER 10001:10001
EXPOSE 8084
ENTRYPOINT ["java", "-Duser.timezone=UTC", "-jar", "/app/app.jar"]
