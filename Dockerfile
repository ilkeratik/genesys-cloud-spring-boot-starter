FROM maven:3.9.9-eclipse-temurin-21-alpine AS build
WORKDIR /app

COPY pom.xml .
COPY genesys-cloud-spring-boot-starter/pom.xml genesys-cloud-spring-boot-starter/pom.xml
COPY genesys-cloud-sample-app/pom.xml genesys-cloud-sample-app/pom.xml
RUN mvn -B -q -pl genesys-cloud-sample-app -am dependency:go-offline

COPY genesys-cloud-spring-boot-starter/src genesys-cloud-spring-boot-starter/src
COPY genesys-cloud-sample-app/src genesys-cloud-sample-app/src
RUN mvn -B -pl genesys-cloud-sample-app -am -DskipTests clean package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring

COPY --from=build /app/genesys-cloud-sample-app/target/*.jar app.jar
COPY wiremock /app/wiremock

EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --start-period=20s --retries=3 \
    CMD wget -qO- http://localhost:${PORT:-8080}/actuator/health/readiness || exit 1
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
