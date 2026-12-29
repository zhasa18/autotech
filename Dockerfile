# syntax=docker/dockerfile:1

FROM eclipse-temurin:21-jdk AS build
WORKDIR /build
# The Node that Maven downloads needs libatomic, which this image does not have.
RUN apt-get update && apt-get install -y --no-install-recommends libatomic1 && rm -rf /var/lib/apt/lists/*

COPY mvnw pom.xml ./
COPY .mvn .mvn
COPY config config
COPY package.json package-lock.json tsconfig.json vite.config.ts ./
COPY src src

# Tests need Docker for Testcontainers, and CI already runs them along with the format check, lint and coverage.
RUN --mount=type=cache,target=/root/.m2 \
	./mvnw -B package -DskipTests -Dcheckstyle.skip -Dspring-javaformat.skip -Djacoco.skip

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --user-group --no-create-home autotech
COPY --from=build /build/target/autotech-*.jar /app/app.jar
USER autotech

# Postgres is a service of its own here; the app must not try to start it.
ENV SPRING_DOCKER_COMPOSE_ENABLED=false
# Listen on the container's own interface (the dev profile says 127.0.0.1). compose.yaml
# publishes the port on the host's 127.0.0.1 only.
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --start-period=60s --retries=5 \
	CMD curl -fs http://localhost:8080/actuator/health/readiness || exit 1
# The image runs the dev profile, so without a password it would accept the committed dev one.
ENTRYPOINT ["sh", "-c", "if [ -z \"$SPRING_SECURITY_USER_PASSWORD\" ]; then echo 'No sign-in password: set APP_PASSWORD in .env (or SPRING_SECURITY_USER_PASSWORD for docker run).' >&2; exit 1; fi; exec java -jar /app/app.jar \"$@\"", "sh"]
