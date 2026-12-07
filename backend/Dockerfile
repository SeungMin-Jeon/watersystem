# 서버 이미지 (D-038). 1단계에서 jar 를 빌드하고, 2단계에는 실행에 필요한 것만 담는다.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
# 빌드 도구와 의존성 목록을 먼저 복사해 받아 둔다. 소스만 바뀌면 이 층은 다시 받지 않는다
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src src
# 테스트는 CI(GitHub Actions)와 개발 PC 에서 돌린다. 이미지 빌드에서는 건너뛴다
RUN ./gradlew --no-daemon bootJar -x test && cp build/libs/backend-*-SNAPSHOT.jar /src/app.jar

FROM eclipse-temurin:25-jre
ENV TZ=Asia/Seoul
WORKDIR /app
# 관리자 권한이 아닌 사용자로 실행한다
RUN useradd --system --no-create-home app
COPY --from=build /src/app.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
