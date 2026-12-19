# syntax=docker/dockerfile:1

FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null
COPY src src
# The commit and version are baked into the jar, so the running service can report its own build.
ARG GIT_COMMIT=unknown
ARG VERSION=
RUN GIT_COMMIT=$GIT_COMMIT ./gradlew --no-daemon bootJar ${VERSION:+-Pversion=$VERSION}

FROM eclipse-temurin:25-jre
# ffprobe and ffmpeg check uploaded videos and take their poster frame. Static builds: two files,
# no packages to install.
COPY --from=mwader/static-ffmpeg:8.0 /ffprobe /ffmpeg /usr/local/bin/
RUN useradd --system --uid 10001 --no-create-home heroweight
WORKDIR /app
COPY --from=build /src/build/libs/*.jar app.jar
USER 10001
ENV PORT=8080 APP_ENV=production
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
