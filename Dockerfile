# Stage 1: Build the executable JAR with Maven Wrapper and Java 21
FROM maven:3.9-eclipse-temurin-21-alpine AS builder

WORKDIR /build

# Copy Maven Wrapper files and POM definition
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

# Normalize line endings for Linux, ensure mvnw is executable,
# and remove Windows-specific JVM flags if present in .mvn/jvm.config
RUN rm -f .mvn/jvm.config \
    && sed -i 's/\r$//' mvnw \
    && chmod +x mvnw

# Copy backend application source code
COPY src/ src/

# Build the executable fat JAR without running tests
RUN ./mvnw -B -DskipTests clean package

# Stage 2: Production runtime image with Eclipse Temurin JRE 21 on Alpine Linux
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Create a non-root system group and user
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

# Copy the generated executable JAR from the builder stage
COPY --from=builder --chown=appuser:appgroup /build/target/TaskMatch-0.0.1-SNAPSHOT.jar /app/app.jar

# Switch to the non-root user
USER appuser

# Expose the default backend port
EXPOSE 8080

# Exec-form ENTRYPOINT to launch the Spring Boot application with container-aware JVM memory options
# 60% max RAM leaves headroom for JVM metaspace, thread stacks, and native buffers within container limits
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60.0", "-XX:+UseG1GC", "-jar", "/app/app.jar"]
