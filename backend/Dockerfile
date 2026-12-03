FROM eclipse-temurin:21.0.13.1_2-jdk-noble@sha256:a6f73619f3c753f282c0c407c5b9b97ca0885745153883fe9aa3aa1c0ee5b22b AS build
WORKDIR /build

# The Maven Wrapper uses curl, unzip and sha256sum to download and verify Maven.
RUN apt-get update \
    && apt-get install -y --no-install-recommends unzip \
    && rm -rf /var/lib/apt/lists/* \
    && command -v curl \
    && command -v unzip \
    && command -v sha256sum

COPY pom.xml mvnw ./
COPY .mvn/wrapper/ .mvn/wrapper/
COPY src/ src/
RUN sh ./mvnw -B clean verify

FROM eclipse-temurin:21.0.13.1_2-jre-noble@sha256:4a673699672c04b06a19246c9e8e9ddfc2ef1bfc92a9a0848700703029a4f28b AS runtime
WORKDIR /app
COPY --from=build /build/target/quizforge-backend-0.1.0.jar ./quizforge.jar

USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/quizforge.jar"]
