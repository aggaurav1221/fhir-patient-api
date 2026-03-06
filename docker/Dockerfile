# ─────────────────────────────────────────────────────────────────────────────
# Multi-stage Dockerfile — FHIR Patient Management API
# Stage 1: Build with Maven + JDK 17
# Stage 2: Run with slim JRE 17 (reduces image from ~500MB to ~180MB)
# Author: Gaurav Aggarwal | github.com/aggaurav1221
# ─────────────────────────────────────────────────────────────────────────────

# ── Stage 1: Build ────────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jdk-alpine AS builder

WORKDIR /build

# Copy dependency descriptors first (layer cache — only invalidated if pom.xml changes)
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 \
    mvn dependency:go-offline -B -q 2>/dev/null || true

# Copy source and build (skip tests — tests run in CI pipeline)
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    mvn clean package -DskipTests -B -q && \
    java -Djarmode=layertools -jar target/fhir-patient-api-*.jar extract

# ── Stage 2: Runtime ──────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine AS runtime

LABEL maintainer="Gaurav Aggarwal <gaurav.aggarwal0012@gmail.com>"
LABEL org.opencontainers.image.title="FHIR Patient Management API"
LABEL org.opencontainers.image.description="FHIR R4 REST API with Spring Boot, MongoDB, Kafka"
LABEL org.opencontainers.image.source="https://github.com/aggaurav1221/fhir-patient-api"
LABEL org.opencontainers.image.version="1.0.0"

# Security: run as non-root user
RUN addgroup -S fhir && adduser -S fhir -G fhir
USER fhir

WORKDIR /app

# Copy layered JAR artifacts (Spring Boot layered JAR for optimal Docker caching)
COPY --from=builder /build/dependencies/          ./
COPY --from=builder /build/spring-boot-loader/    ./
COPY --from=builder /build/snapshot-dependencies/ ./
COPY --from=builder /build/application/           ./

# JVM tuning for containerised environment
ENV JAVA_OPTS="\
  -Xms256m \
  -Xmx512m \
  -XX:+UseG1GC \
  -XX:MaxGCPauseMillis=200 \
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=75.0 \
  -Djava.security.egd=file:/dev/./urandom \
  -Dspring.backgroundpreinitializer.ignore=true"

EXPOSE 8080

# Kubernetes liveness probe target
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health/liveness || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
