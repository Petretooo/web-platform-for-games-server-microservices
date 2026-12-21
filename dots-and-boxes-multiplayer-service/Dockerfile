# INF-06: multi-stage build. Build from the repo root:
#   docker build -f dots-and-boxes-multiplayer-service/Dockerfile -t web-platform/dots-and-boxes-multiplayer-service:local .
# The whole source tree is copied because the parent POM lists every
# module in the reactor; only dots-and-boxes-multiplayer-service (and its dependencies) is built.
FROM maven:3.9.11-eclipse-temurin-25 AS build
WORKDIR /build
COPY . .
RUN mvn -q -pl dots-and-boxes-multiplayer-service -am package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/dots-and-boxes-multiplayer-service/target/dots-and-boxes-multiplayer-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "app.jar"]
