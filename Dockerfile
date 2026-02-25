FROM gradle:8-jdk22 AS build

WORKDIR /home/gradle/project

COPY settings.gradle build.gradle ./
COPY src ./src

RUN gradle --no-daemon jar

FROM eclipse-temurin:22-jre

WORKDIR /app

COPY --from=build /home/gradle/project/build/libs/XML-to-DB-converter-1.0-SNAPSHOT.jar app.jar

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
