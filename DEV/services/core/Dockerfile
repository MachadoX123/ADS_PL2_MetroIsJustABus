# Build  
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Copy POM first for dependency caching
COPY pom.xml .
RUN mvn -B dependency:go-offline || true

# Copy source and build
COPY src ./src
RUN mvn -B package -DskipTests

# Run 
FROM eclipse-temurin:21-jre-alpine AS production

RUN apk add --no-cache curl

WORKDIR /app
COPY --from=build /app/target/*.jar app.jar

# Set git SHA as label to trace the build to a commit
ARG BUILD_SHA=unknown
LABEL org.opencontainers.image.revision="${BUILD_SHA}"

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
HEALTHCHECK --interval=10s --timeout=5s --retries=12 --start-period=30s \
  CMD curl -f http://localhost:8080/api/v1/core/health || exit 1
