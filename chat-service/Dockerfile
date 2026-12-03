# =============================================================================
# ChatPulse Service Dockerfile
# Multi-stage build: Maven 3.9 + Temurin JDK 17 -> Temurin JRE 17 Alpine
# =============================================================================

# -----------------------------------------------------------------------------
# Stage 1: Build JAR with Maven & Eclipse Temurin JDK 17
# -----------------------------------------------------------------------------
FROM maven:3.9.6-eclipse-temurin-17-alpine AS builder

WORKDIR /build

# Copy POM and pre-fetch dependencies for efficient Docker layer caching
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy application source code and compile standalone executable JAR
COPY src ./src
RUN mvn clean package -DskipTests -B

# -----------------------------------------------------------------------------
# Stage 2: Production Lightweight JRE 17 Runtime
# -----------------------------------------------------------------------------
FROM eclipse-temurin:17-jre-alpine AS runner

WORKDIR /app

# Install curl for container health check
RUN apk add --no-cache curl tzdata

# Create dedicated non-root application user for container security
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Create uploads directory and assign ownership
RUN mkdir -p /app/uploads && chown -R appuser:appgroup /app

# Copy packaged JAR from builder stage
COPY --from=builder /build/target/chat-service.jar app.jar
RUN chown appuser:appgroup app.jar

# Switch to non-root user
USER appuser

# Exposed server port
EXPOSE 8080

# Environment variables with sensible production defaults
ENV SPRING_PROFILES_ACTIVE=prod \
    SERVER_PORT=8080 \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"

# Container healthcheck
HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=3 \
  CMD sh -c 'curl -f http://localhost:${PORT:-${SERVER_PORT:-8080}}/actuator/health || exit 1'

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]

