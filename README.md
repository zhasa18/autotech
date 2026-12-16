# Autotech Job Ledger

Invoicing app for an auto body shop. The goal is to create a customer invoice and print it from the browser.


## Stack

- Backend: Java 21, Spring Boot 4, Maven, Spring Data JPA, PostgreSQL 16, Flyway, Testcontainers. It serves a JSON API under `/api`.
- Frontend: React 19 single-page app with TypeScript, React Router, Vite and Tailwind CSS, in `src/main/frontend`. Tested with Vitest.

Maven builds both: `frontend-maven-plugin` downloads Node, runs `npm ci`, then `npm run build`, which type-checks the React app and bundles it into `target/classes/static`. Spring Boot serves those files, so the app is still one jar on one port.

### How the pieces fit

- `src/main/java/.../*ApiController.java`: REST endpoints the React pages call (`/api/invoices`, `/api/settings`, `/api/session`).
- `common/SecurityConfig.java`: session login at `POST /api/login`, logout at `POST /api/logout`, CSRF token in the `XSRF-TOKEN` cookie. API calls without a session get 401 and the app shows its sign-in screen.
- `common/SpaController.java`: returns the React app's `index.html` for page URLs such as `/invoices/42/edit`, so refreshing any page works.
- `common/ApiExceptionHandler.java`: turns validation failures into `400` responses with an `errors` map from field to message, which the forms show next to each field.
- `src/main/frontend/src/pages`: one React component per page. `api.ts` wraps `fetch`, `types.ts` mirrors the Java records.

## Requirements

- JDK 21, with `JAVA_HOME` pointing to it
- Docker

## Run

```bash
./mvnw spring-boot:run
```

This starts Postgres through Docker Compose and runs the app on http://localhost:8080. Sign in with the dev user set in `src/main/resources/application-dev.yml`.

To run it in the background instead, use `./start.sh`. It waits until the app is ready, then prints the URL; logs go to `.run/app.log`. `./stop.sh` stops the app and Postgres, and keeps the database data.

`./test.sh` runs all tests, `./test.sh MoneyTests` runs one class, and `./test.sh --ci` runs the format check, lint and tests like CI does. Docker must be running, because the database tests start Postgres in a container.

Database settings can be overridden with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. The defaults are for local development only.

## Working on the frontend

For hot reload while editing React code, run the Spring Boot app as above, then in a second terminal:

```bash
npm install
npm run dev
```

Open http://localhost:5173. Vite reloads the page as you edit, and passes `/api` calls to the app on port 8080. `npm test` runs the frontend tests on their own.

## Test

```bash
./mvnw clean verify
```

This runs the Java tests and the frontend tests. Java tests start their own Postgres container, so Docker must be running. Afterwards, `target/site/jacoco/index.html` shows which Java code the tests cover.

## Health checks

- `/actuator/health`
- `/actuator/health/liveness`
- `/actuator/health/readiness`
