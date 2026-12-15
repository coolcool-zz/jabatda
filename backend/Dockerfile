# syntax=docker/dockerfile:1

# 1단계: jar 빌드. 테스트는 이미지 빌드에서 돌리지 않는다. (./gradlew test 로 따로 확인한다)
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# 의존성이 바뀌지 않으면 이 층까지 캐시를 다시 쓴다.
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon dependencies > /dev/null

COPY src src
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon bootJar -x test

# 2단계: 실행. JRE만 담는다.
FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --no-create-home jabatda
WORKDIR /app
COPY --from=build /workspace/build/libs/*.jar app.jar
USER jabatda
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
