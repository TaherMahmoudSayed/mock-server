FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn dependency:go-offline
COPY src ./src
RUN mvn clean package -DskipTests

FROM amazoncorretto:17-alpine
WORKDIR /app
COPY --from=builder /app/target/balance-api-1.0.0.jar app.jar
EXPOSE 8080

# Default value inside container
ENV SOCKET_RESPONSE_TIME=7000

ENTRYPOINT ["java", "-jar", "app.jar"]