# Autotech Job Ledger

Invoicing app for Autotech LLC, an auto body shop in Coralville, IA. The goal is to create a customer invoice and print it from the browser.

Current version: **1.0.0**. This version is the project foundation: there are no invoice pages yet.

## Stack

Java 21, Spring Boot 4, Maven, Thymeleaf, Spring Data JPA, PostgreSQL 16, Flyway, Testcontainers.

## Requirements

- JDK 21, with `JAVA_HOME` pointing to it
- Docker

## Run

```bash
./mvnw spring-boot:run
```

This starts Postgres through Docker Compose and runs the app on http://localhost:8080. Log in with the username `user` and the generated password printed in the startup log.

To run it in the background instead, use `./start.sh`. It waits until the app is ready, then prints the URL and login password; logs go to `.run/app.log`. `./stop.sh` stops the app and Postgres, and keeps the database data.

Database settings can be overridden with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. The defaults are for local development only.

## Test

```bash
./mvnw clean verify
```

Tests start their own Postgres container, so Docker must be running.

## Health checks

- `/actuator/health`
- `/actuator/health/liveness`
- `/actuator/health/readiness`
