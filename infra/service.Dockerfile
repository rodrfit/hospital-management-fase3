FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
ARG SERVICE_MODULE
RUN mvn -B -pl "${SERVICE_MODULE}" -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
ARG SERVICE_MODULE
COPY --from=build --chown=app:app /workspace/${SERVICE_MODULE}/target/${SERVICE_MODULE}-*.jar /app/app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
