# --- сборка fat jar ---
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# сначала только файлы Gradle: слой со скачанным Gradle и плагинами кешируется между сборками
# (задачу `dependencies` здесь не используем — она резолвит служебные конфигурации плагина Ktor и очень долго висит)
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
RUN sed -i 's/\r$//' gradlew && chmod +x gradlew && ./gradlew --no-daemon --console=plain help

COPY src src
RUN ./gradlew --no-daemon --console=plain buildFatJar

# --- запуск ---
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/build/libs/ktor-tasks.jar app.jar

# Heroku/Render передают порт через PORT, локально — 8080
ENV PORT=8080
EXPOSE 8080
CMD ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
