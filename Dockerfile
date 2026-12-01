FROM eclipse-temurin:21-jdk AS java21

FROM eclipse-temurin:25-jdk AS build

COPY --from=java21 /opt/java/openjdk /opt/jdk21

WORKDIR /app

COPY . .

RUN sed -i 's/\r$//' gradlew && chmod +x gradlew

RUN ./gradlew buildFatJar --no-daemon -Porg.gradle.java.installations.paths=/opt/jdk21

FROM eclipse-temurin:25-jre

WORKDIR /app

COPY --from=build /app/build/libs/KlexiBaack-all.jar server.jar

ENV PORT=10000

EXPOSE 10000

CMD ["java", "-Xmx320m", "-jar", "server.jar"]
