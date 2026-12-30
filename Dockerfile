FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /source
COPY pom.xml .
COPY src/main src/main
RUN mvn -B -ntp package -DskipTests
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /source/target/payment-api-*.jar /app/service.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/service.jar"]
