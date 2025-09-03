FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

COPY build/libs/github-repo-activity-connector.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]