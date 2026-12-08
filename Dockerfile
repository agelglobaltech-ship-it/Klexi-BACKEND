FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /app
COPY . .
RUN chmod +x gradlew
RUN ./gradlew installDist --no-daemon

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
COPY --from=build /app/build/install/* /app/
EXPOSE 8081
CMD ["sh", "-c", "./bin/$(ls bin | grep -v '\\.bat$')"]