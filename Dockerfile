FROM node:24-alpine AS web
WORKDIR /web
COPY web/package.json web/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY web/ ./
RUN npm run build

FROM maven:3-eclipse-temurin-25 AS server
WORKDIR /server
COPY server/pom.xml ./
COPY server/src src
COPY --from=web /web/dist src/main/resources/static
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -q package -DskipTests

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
RUN adduser -D -H app
COPY --from=server /server/target/koperasi.jar app.jar
USER app
EXPOSE 8090
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "app.jar"]
