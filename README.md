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
- `vehicle/VehicleCatalogService.java`: the makes and models offered on the invoice form. Models are stored in the `vehicle_model` table, which starts with a copy of [vPIC](https://vpic.nhtsa.dot.gov/api/), the free US government vehicle database, so the lists work offline. `VehicleModelRefresher.java` adds new models from vPIC once a month. Filling in the car from its VIN calls vPIC directly and needs the internet.
- `src/main/frontend/src/pages`: one React component per page. `api.ts` wraps `fetch`, `types.ts` mirrors the Java records.

## Requirements

- JDK 21, with `JAVA_HOME` pointing to it
- Docker

## Run

```bash
./mvnw spring-boot:run
```

This starts Postgres through Docker Compose and runs the app on http://localhost:8080. Sign in with the dev user set in `src/main/resources/application-dev.yml`.

For day-to-day development, use `./start.sh` instead. It starts Postgres, the app and the Vite dev server in the background, waits until they are ready, then prints the URLs. Develop at http://localhost:3000, where React changes appear instantly; http://localhost:8080 serves the app as Maven built it. Java changes restart the app automatically through Spring Boot DevTools once they are compiled, for example by your editor on save. Logs go to `.run/app.log` and `.run/vite.log`. `./stop.sh` stops Vite, the app and Postgres, and keeps the database data.

`./test.sh` runs all tests, `./test.sh MoneyTests` runs one class, and `./test.sh --ci` runs the format check, lint and tests like CI does. Docker must be running, because the database tests start Postgres in a container.

`./seed.sh` fills an empty local database with sample shop settings, customers, vehicles and invoices. Start the app once first so the tables exist. `./seed.sh --reset` deletes all customers, vehicles and invoices before adding the sample data.

Database settings can be overridden with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. The defaults are for local development only.

## Working on the frontend

`./start.sh` already runs the Vite dev server. To run it by hand instead, start the Spring Boot app, then in a second terminal:

```bash
npm install
npm run dev
```

Open http://localhost:3000. Vite updates the page as you edit, and passes `/api` calls to the app on port 8080. `npm test` runs the frontend tests on their own. Node doesn't have to be installed: Maven downloads it to `target/node`, and `./start.sh` uses that copy when there is no system Node.

## Test

```bash
./mvnw clean verify
```

This runs the Java tests and the frontend tests. Java tests start their own Postgres container, so Docker must be running. Afterwards, `target/site/jacoco/index.html` shows which Java code the tests cover.

## Health checks

- `/actuator/health`
- `/actuator/health/liveness`
- `/actuator/health/readiness`
