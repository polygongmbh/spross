# The sync server as `scripts/sync-deploy.sh` ships it: Gradle's installDist, prebuilt, on a JRE.
FROM eclipse-temurin:21-jre-alpine
RUN adduser -S -D -H -u 10001 spross
COPY server /app
USER 10001
ENV DATA_DIR=/data PORT=8080
EXPOSE 8080
HEALTHCHECK --interval=60s --timeout=5s CMD wget -qO- http://127.0.0.1:8080/healthz || exit 1
ENTRYPOINT ["/app/bin/server"]
