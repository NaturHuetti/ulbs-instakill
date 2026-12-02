### --- Stage 1: Build the application --- ###
FROM docker.io/library/gradle:jdk21-corretto AS build
WORKDIR /build

# Copy Gradle wrapper and build files
COPY gradlew gradlew
COPY build.gradle.kts settings.gradle.kts ./
COPY gradle/ gradle

# Copy the source code
COPY src src
COPY media media
RUN chmod +x gradlew

# Build the application
RUN ./gradlew assemble --no-daemon

### --- Stage 2: Run the application --- ###
FROM docker.io/library/gradle:jdk21-corretto
WORKDIR /app

# Copy the built jar from the build stage
COPY --from=build /build/build/libs/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
