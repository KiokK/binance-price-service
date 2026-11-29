FROM gradle:8.14-jdk17 AS build
WORKDIR /home/gradle/project

COPY --chown=gradle:gradle build.gradle settings.gradle ./
RUN gradle dependencies --no-daemon --quiet > /dev/null

COPY --chown=gradle:gradle src src
RUN gradle bootJar --no-daemon -x test

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

RUN addgroup -S app && adduser -S app -G app
COPY --from=build --chown=app:app /home/gradle/project/build/libs/app.jar app.jar
USER app

ENTRYPOINT ["java", "-jar", "app.jar"]
