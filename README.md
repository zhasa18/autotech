# Autotech Job Ledger

Invoicing app for an auto body shop. The goal is to create a customer invoice and print it from the browser.


## Stack

- Backend: Java 21, Spring Boot 4, Maven, Spring Data JPA, PostgreSQL 16, Flyway, Testcontainers. It serves a JSON API under `/api`.
- Frontend: React 19 single-page app with TypeScript, React Router, Vite and Tailwind CSS, in `src/main/frontend`. Tested with Vitest.

Maven builds both: `frontend-maven-plugin` downloads Node, runs `npm ci`, then `npm run build`, which type-checks the React app and bundles it into `target/classes/static`. Spring Boot serves those files, so the app is still one jar on one port.

### How the pieces fit

- `src/main/java/.../*ApiController.java`: REST endpoints the React pages call (`/api/invoices`, `/api/customers`, `/api/settings`, `/api/session`).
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

This starts Postgres through Docker Compose and runs the app on http://localhost:8080. Sign in with the dev user set in `src/main/resources/application-dev.yml`. Because that login is committed, the dev server only accepts connections from this computer.

For day-to-day development, use `./start.sh` instead. It starts Postgres, the app and the Vite dev server in the background, waits until they are ready, then prints the URLs. Develop at http://localhost:3000, where React changes appear instantly; http://localhost:8080 serves the app as Maven built it. Java changes restart the app automatically through Spring Boot DevTools once they are compiled, for example by your editor on save. Logs go to `.run/app.log` and `.run/vite.log`. `./stop.sh` stops Vite, the app and Postgres, and keeps the database data.

`./test.sh` runs all tests, `./test.sh MoneyTests` runs one class, and `./test.sh --ci` runs the format check, lint and tests like CI does. Docker must be running, because the database tests start Postgres in a container.

`./seed.sh` fills an empty local database with sample shop settings, customers, vehicles and invoices. Start the app once first so the tables exist. `./seed.sh --reset` deletes all customers, vehicles and invoices before adding the sample data.

Database settings can be overridden with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. The defaults are for local development only.

Sign-in is refused for up to 15 minutes to an address that fails 5 times within 15 minutes. The count is kept in memory, so restarting the app clears it.

## Run with Docker

This runs the database and the app in containers, so only Docker is needed.

```bash
cp .env.example .env    # then edit .env: set APP_PASSWORD and change DB_PASSWORD
docker compose up --build -d
```

Open http://localhost:8080 and sign in with `APP_USERNAME` and `APP_PASSWORD` from `.env`. The app does not start without `APP_PASSWORD`; `docker compose logs app` shows why.

- Stop: `docker compose down`. The data is kept in the `autotech-db` volume.
- Update: `git pull && docker compose up --build -d`.
- **Delete all data:** `docker compose down -v` removes the volume with every customer, vehicle and invoice. It cannot be undone.

`DB_USERNAME` and `DB_PASSWORD` take effect only when the database is first created. If the `autotech-db` volume already exists, for example from development, keep the values it was created with (`autotech` by default).

The app only accepts connections from this computer. To reach it from other devices, change `127.0.0.1:${APP_PORT:-8080}:8080` in `compose.yaml` to `${APP_PORT:-8080}:8080`. The app is served over plain HTTP. Sign-in attempts are limited per client address (per /64 network for IPv6), so if every device shows up as one address, as in some Docker setups, one device's failed attempts can lock out the others: fail a sign-in from a second device and check the address logged in `docker compose logs app`. Before you do:

- Use a long, unique `APP_PASSWORD`.
- Only do it on the shop's own private network: never on guest or shared Wi-Fi, and never forward the port from the router to the internet.
- Docker-published ports usually bypass host firewalls such as `ufw`, so don't count on one to block other devices.
- For anything beyond a trusted local network, put an HTTPS reverse proxy (for example Caddy) in front of the app.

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
