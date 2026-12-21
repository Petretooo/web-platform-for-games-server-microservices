# INF-06: multi-stage build. Build from the repo root:
#   docker build -f api-gateway/Dockerfile -t web-platform/api-gateway:local .
# The whole source tree is copied because the parent POM lists every
# module in the reactor; only api-gateway (and its dependencies) is built.
FROM maven:3.9.11-eclipse-temurin-25 AS build
WORKDIR /build
COPY . .
RUN mvn -q -pl api-gateway -am package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/api-gateway/target/api-gateway-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
