# syntax=docker/dockerfile:1
# One image recipe for both Spring Boot apps. Build from the backend folder:
#   docker build --build-arg APP=game-service -t hagglemaster-game backend
#   docker build --build-arg APP=bff -t hagglemaster-bff backend
# Tests do not run here; CI runs ./mvnw verify for each app before images are built.
# Base images are pinned by tag and digest (docs/10-decisions.md).

FROM eclipse-temurin:21.0.13.1_2-jdk-noble@sha256:a14f6874e06bff96fbb3eba067a30fdb3581cf6ec59e1666b0e32b8635242138 AS build
ARG APP
WORKDIR /build
COPY ${APP}/.mvn/ .mvn/
COPY ${APP}/mvnw ${APP}/pom.xml ./
COPY ${APP}/src/ src/
RUN --mount=type=cache,target=/root/.m2 \
    test -n "${APP}" \
    && ./mvnw -B -ntp -q package -DskipTests -Dspotless.check.skip=true \
    && java -Djarmode=tools -jar target/${APP}-*.jar extract --layers --launcher --destination extracted

FROM eclipse-temurin:21.0.13.1_2-jre-noble@sha256:db4cf61361c5cea7f09b6bbfecfc909f5be488e00f8fb03a17c4426df1e05a25
RUN groupadd --system app && useradd --system --gid app --no-create-home --shell /usr/sbin/nologin app
WORKDIR /app
# Layers from least to most often changed, so a code change only replaces the last one.
COPY --from=build /build/extracted/dependencies/ ./
COPY --from=build /build/extracted/spring-boot-loader/ ./
COPY --from=build /build/extracted/snapshot-dependencies/ ./
COPY --from=build /build/extracted/application/ ./
USER app
# The heap follows the container memory limit set in docker-compose.yml.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
