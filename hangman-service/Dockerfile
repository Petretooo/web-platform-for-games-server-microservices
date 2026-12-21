# INF-06: multi-stage build. Build from the repo root:
#   docker build -f hangman-service/Dockerfile -t web-platform/hangman-service:local .
# The whole source tree is copied because the parent POM lists every
# module in the reactor; only hangman-service (and its dependencies) is built.
FROM maven:3.9.11-eclipse-temurin-25 AS build
WORKDIR /build
COPY . .
RUN mvn -q -pl hangman-service -am package -DskipTests

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/hangman-service/target/hangman-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]
