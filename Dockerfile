# ---- build stage -----------------------------------------------------------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
# warm the dependency cache for faster incremental builds
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---- runtime stage ---------------------------------------------------------
FROM eclipse-temurin:21-jre

LABEL org.opencontainers.image.title="ziyuan77-web-java" \
      org.opencontainers.image.description="Java (Spring Boot) rewrite of the ziyuan77 web site"

ENV TZ=Asia/Shanghai \
    DOCKER_CONTAINER=true \
    LOG_DIRECTORY=/usr/src/app/logs \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -Dfile.encoding=UTF-8"

WORKDIR /usr/src/app
RUN mkdir -p /usr/src/app/logs \
    && apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

COPY --from=build /build/target/web-java.jar /usr/src/app/web-java.jar

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=40s --retries=3 \
    CMD ["sh", "-c", "curl -fsS -o /dev/null http://127.0.0.1:8080/ping || exit 1"]

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /usr/src/app/web-java.jar"]
