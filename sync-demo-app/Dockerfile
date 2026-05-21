FROM eclipse-temurin:17-jdk AS build

WORKDIR /workspace
COPY . .

RUN chmod +x ./gradlew \
    && ./gradlew --no-daemon --console=plain :sync-demo-app:installDist

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build /workspace/sync-demo-app/build/install/sync-demo-app ./

EXPOSE 8080

ENTRYPOINT ["./bin/sync-demo-app"]
