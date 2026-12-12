# syntax=docker/dockerfile:1

FROM eclipse-temurin:21-jdk-noble AS builder
WORKDIR /workspace

COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon

COPY src ./src
RUN ./gradlew bootJar -x test --no-daemon && \
    cp build/libs/*-SNAPSHOT.jar /workspace/casio-mcp.jar

FROM eclipse-temurin:21-jre-noble AS runtime
WORKDIR /app

COPY --from=builder /workspace/casio-mcp.jar /app/casio-mcp.jar

ENV TMPDIR=/tmp \
    CASIOMCP_BIND_ADDRESS=0.0.0.0 \
    CASIOMCP_PORT=8081 \
    CASIOMCP_DB_PATH=/data/casio.db \
    CASIOMCP_PROTECT_MCP=false

EXPOSE 8081

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=50.0", "-Djava.io.tmpdir=/tmp", "-Dorg.sqlite.tmpdir=/tmp", "-jar", "/app/casio-mcp.jar"]
