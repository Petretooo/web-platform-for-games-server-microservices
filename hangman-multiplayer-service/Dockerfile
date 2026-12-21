# INF-06: multi-stage build. Build from the repo root:
#   docker build -f hangman-multiplayer-service/Dockerfile -t web-platform/hangman-multiplayer-service:local .
# The whole source tree is copied because the parent POM lists every
# module in the reactor; only hangman-multiplayer-service (and its dependencies) is built.
FROM maven:3.9.11-eclipse-temurin-25 AS build
WORKDIR /build
COPY . .
RUN mvn -q -pl hangman-multiplayer-service -am package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/hangman-multiplayer-service/target/hangman-multiplayer-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8087
ENTRYPOINT ["java", "-jar", "app.jar"]
