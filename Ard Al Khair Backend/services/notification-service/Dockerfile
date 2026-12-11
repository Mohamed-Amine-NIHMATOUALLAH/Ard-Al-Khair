FROM eclipse-temurin:21-jre-jammy AS runtime
WORKDIR /app

# Utilisateur non-root (UID 1001)
RUN groupadd --gid 1001 notification && \
    useradd --uid 1001 --gid 1001 --no-create-home notification

COPY target/notification-service-*.jar app.jar

USER 1001:1001
EXPOSE 8086
HEALTHCHECK --interval=5s --timeout=4s --retries=30 \
    CMD wget -q -O /dev/null http://127.0.0.1:8086/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
