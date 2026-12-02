FROM docker.io/library/maven:3.9-eclipse-temurin-25@sha256:93b8a14ea2f412782e4e842651273b4d903e35cc496284f178fbbe2d67d00976 AS build
WORKDIR /build
COPY pom.xml .
COPY src/main src/main
RUN mvn -B -ntp -DskipTests package

FROM docker.io/library/eclipse-temurin:25-jre-noble@sha256:04c0a4b8142d7076cdf29a1620086935887ecb45568a24fb881234863a94ef7a
WORKDIR /app
COPY --from=build /build/target/study-app-backend-*.jar app.jar
USER 10001:10001
ENV SPRING_PROFILES_ACTIVE=render
EXPOSE 10000
ENTRYPOINT ["java", "-Xmx240m", "-Xss512k", "-XX:+UseSerialGC", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
