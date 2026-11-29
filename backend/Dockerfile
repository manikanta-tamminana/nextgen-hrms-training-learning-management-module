# Stage 1: build the jar
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
# Tests run in CI; they start their own database.
RUN mvn -B -q clean package -DskipTests

# Stage 2: run it as an unprivileged user
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN useradd --system --uid 10001 hrms && mkdir -p /app/uploads/certificates && chown -R hrms /app/uploads
COPY --from=build /app/target/hrms-*.jar app.jar
USER hrms
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
