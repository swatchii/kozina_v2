FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

COPY pom.xml ./
COPY src ./src
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn -B -q -DskipTests package

FROM eclipse-temurin:21-jre-alpine
RUN apk upgrade --no-cache && addgroup -S kouzina && adduser -S -G kouzina kouzina
WORKDIR /app
COPY --from=build /workspace/target/kouzina-api-*.jar app.jar

USER kouzina
EXPOSE 8080
ENV JAVA_OPTS=""

HEALTHCHECK --interval=10s --timeout=3s --start-period=30s --retries=5 \
  CMD wget -qO- http://localhost:8080/actuator/health >/dev/null 2>&1 || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
