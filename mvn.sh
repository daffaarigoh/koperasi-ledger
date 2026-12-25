#!/bin/sh
# Runs Maven with Java 25 in Docker, so nothing needs to be installed. Example: ./mvn.sh test
cd "$(dirname "$0")" || exit 1
root=$(pwd -W 2>/dev/null || pwd)
export MSYS_NO_PATHCONV=1
exec docker run --rm \
  -v "$root/server:/app" -v koperasi-maven:/root/.m2 -v koperasi-target:/app/target -w /app \
  -v /var/run/docker.sock:/var/run/docker.sock -e TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal \
  --add-host host.docker.internal:host-gateway -e MAVEN_OPTS=-Xmx512m \
  maven:3-eclipse-temurin-25 mvn -B -ntp "$@"
