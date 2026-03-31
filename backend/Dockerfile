# =============================================================================
# Spring Boot — Multi-stage Dockerfile
# Stage 1 (builder): Maven compiles and packages the JAR
# Stage 2 (runtime): Minimal JRE image runs the pre-built JAR
#
# Why multi-stage? The builder image (~800MB) is discarded after compilation.
# The runtime image is ~200MB — far smaller and safer (no build tools in prod).
# =============================================================================

# --- Stage 1: Build ---
FROM maven:3.9.7-eclipse-temurin-21 AS builder
WORKDIR /app

# Copy POM first and download dependencies separately.
# Docker caches this layer — if only source changes, deps are NOT re-downloaded.
COPY pom.xml .
RUN mvn dependency:go-offline -q

# Now copy source and build (this layer busts only when src changes)
COPY src ./src
RUN mvn package -DskipTests -q


# --- Stage 2: Runtime ---
FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app

# Create a non-root user — running as root in containers is a security risk
RUN addgroup -S storymaker && adduser -S storymaker -G storymaker

# Copy the executable JAR from the builder stage
COPY --from=builder /app/target/storymaker-backend-*.jar app.jar

# Set file ownership
RUN chown storymaker:storymaker app.jar
USER storymaker

EXPOSE 8080

# JVM tuning for containers:
# -XX:+UseContainerSupport  — respects Docker memory limits (not host RAM)
# -XX:MaxRAMPercentage=75.0 — use up to 75% of the container's memory limit
ENTRYPOINT ["java", \
  "-XX:+UseContainerSupport", \
  "-XX:MaxRAMPercentage=75.0", \
  "-Djava.security.egd=file:/dev/./urandom", \
  "-jar", "app.jar"]
