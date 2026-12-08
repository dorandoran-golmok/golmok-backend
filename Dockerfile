FROM eclipse-temurin:17-jdk AS build
WORKDIR /workspace
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN ./gradlew --no-daemon bootJar -x test

FROM eclipse-temurin:17-jre AS runtime-base
RUN groupadd --system golmok && useradd --system --gid golmok --create-home --home-dir /home/golmok golmok
WORKDIR /app
ENV SPRING_PROFILES_ACTIVE=prod \
    TZ=UTC
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]

FROM runtime-base AS prebuilt
COPY build/libs/golmok-backend-*.jar /app/app.jar
USER golmok

FROM runtime-base AS runtime
COPY --from=build /workspace/build/libs/golmok-backend-*.jar /app/app.jar
USER golmok
