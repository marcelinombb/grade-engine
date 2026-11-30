# Stage 1: Build Spring Boot JAR with Maven + JDK 21
FROM maven:3.9-eclipse-temurin-21-alpine AS builder

WORKDIR /app

# Cache dependencies first
COPY pom.xml .
RUN mvn --batch-mode --no-transfer-progress dependency:go-offline

# Copy source and build executable JAR
COPY src ./src
RUN mvn --batch-mode --no-transfer-progress clean package -DskipTests

# Stage 2: Minimal JRE 21 runtime
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Install wget for container healthcheck and create non-root user
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --from=builder /app/target/academic-formula-platform-*.jar app.jar
RUN chown -R appuser:appgroup /app

USER appuser

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=20s --retries=5 \
  CMD wget -qO- http://localhost:8080/api/v1/formulas >/dev/null 2>&1 || exit 1

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
