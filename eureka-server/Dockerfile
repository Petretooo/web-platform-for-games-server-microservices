# INF-06: multi-stage build. Build from the repo root:
#   docker build -f eureka-server/Dockerfile -t web-platform/eureka-server:local .
# The whole source tree is copied because the parent POM lists every
# module in the reactor; only eureka-server (and its dependencies) is built.
FROM maven:3.9.11-eclipse-temurin-25 AS build
WORKDIR /build
COPY . .
RUN mvn -q -pl eureka-server -am package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/eureka-server/target/eureka-server-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8761
ENTRYPOINT ["java", "-jar", "app.jar"]
