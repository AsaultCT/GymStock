FROM eclipse-temurin:25-jdk AS build
WORKDIR /work
COPY . .
RUN chmod +x mvnw && ./mvnw -B package
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /work/target/gymstock-1.0.0.jar app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "app.jar"]
