<div align="center">

# Autotech

**Invoicing for an auto body shop: write up the job, track what's owed, print the invoice.**

[![CI](https://github.com/zhasa18/autotech/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/zhasa18/autotech/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-5c1a1b)
![Spring Boot 4](https://img.shields.io/badge/Spring_Boot-4-5c1a1b)
![React 19](https://img.shields.io/badge/React-19-5c1a1b)
![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-5c1a1b)

[Features](#features) · [Quick start](#quick-start) · [Development](#development) · [How it works](#how-it-works) · [Running it in the shop](#running-it-in-the-shop)

<img src="docs/images/invoice-list.png" alt="Invoice list showing each invoice's customer, vehicle, total, balance and a paid, part paid or open status" width="900">

</div>

## Features

- **Invoices with parts and labor.** Charge by quantity, by the hour, or as a flat amount. Totals update as you type.
- **Balances at a glance.** Record the payment method and amount paid; every invoice shows as open, part paid or paid.
- **Returning customers.** Search by name, phone or email, then pick one of their saved vehicles. Past invoices keep the details they were written with.
- **Vehicle lookup.** Choose from US makes and models, or enter a VIN to fill in the vehicle.
- **Clean printouts.** Letter-size, black on white, with your shop's name, address and phone at the top.
- **Works on a phone.** Every page adapts to a small screen.

Sales tax is not calculated yet ([#4](https://github.com/zhasa18/autotech/issues/4)); the printed invoice leaves a blank line for it.

### Writing an invoice

<img src="docs/images/invoice-form.png" alt="Invoice form with customer and vehicle details on the left and a running balance on the right" width="900">

### Viewing an invoice

<img src="docs/images/invoice-view.png" alt="Invoice page with customer, vehicle, line items, notes and the balance due" width="900">

### On paper and on a phone

<table>
  <tr>
    <th>Printed invoice</th>
    <th>Invoice list</th>
    <th>Invoice</th>
  </tr>
  <tr>
    <td valign="top"><img src="docs/images/invoice-print.png" alt="Black and white printed invoice" width="400"></td>
    <td valign="top"><img src="docs/images/phone-list.png" alt="Invoice list on a phone" width="230"></td>
    <td valign="top"><img src="docs/images/phone-view.png" alt="Single invoice on a phone" width="230"></td>
  </tr>
</table>

<sub>All customers, vehicles and shop details shown are made-up sample data from `./seed.sh`.</sub>

## Quick start

Only [Docker](https://docs.docker.com/get-docker/) is needed. This runs the database and the app in containers.

```bash
git clone https://github.com/zhasa18/autotech.git
cd autotech
cp .env.example .env    # then edit .env: set APP_PASSWORD and change DB_PASSWORD
docker compose up --build -d
```

Open http://localhost:8080 and sign in with `APP_USERNAME` and `APP_PASSWORD` from `.env`. The app does not start without `APP_PASSWORD`; `docker compose logs app` shows why. Then add your shop's details under **Settings** so they appear on printed invoices.

To change the code, see [Development](#development). For updates and access from other devices, see [Running it in the shop](#running-it-in-the-shop).

## Development

You need JDK 21, with `JAVA_HOME` pointing to it, and Docker. Node is optional: Maven downloads its own copy to `target/node`.

```bash
./start.sh    # start Postgres, the app and the Vite dev server
./seed.sh     # optional: add sample customers, vehicles and invoices
```

| URL | What it serves |
| --- | --- |
| http://localhost:3000 | Develop here. React changes appear instantly; `/api` calls go to port 8080. |
| http://localhost:8080 | The app as Maven built it. |

Sign in with the development login in `application-dev.yml`. It is public, so it is only for your own computer: the dev server refuses connections from anywhere else, and that login must never work on a hosted copy.

Java changes restart the app automatically through Spring Boot DevTools once they are compiled, for example by your editor on save.

### Scripts

| Command | What it does |
| --- | --- |
| `./start.sh` | Starts everything in the background and waits until it is ready. Logs go to `.run/app.log` and `.run/vite.log`. |
| `./stop.sh` | Stops Vite, the app and Postgres. Keeps the database data. |
| `./seed.sh` | Fills an empty database with sample data. Start the app once first so the tables exist. |
| `./seed.sh --reset` | **Deletes all customers, vehicles and invoices**, then adds the sample data. |
| `./test.sh` | Runs all tests. |
| `./test.sh MoneyTests` | Runs one test class. |
| `./test.sh --ci` | Runs the format check, lint and tests, like CI does. |

<details>
<summary>Running the pieces by hand</summary>

`./mvnw spring-boot:run` starts Postgres through Docker Compose and runs the app on http://localhost:8080.

For the frontend, start the app, then in a second terminal:

```bash
npm install
npm run dev
```

`npm test` runs the frontend tests on their own.

Database settings can be overridden with `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. The defaults are for local development only.

</details>

### Tests

```bash
./mvnw clean verify
```

This runs the Java and frontend tests. The Java tests start their own Postgres container, so Docker must be running. Afterwards, `target/site/jacoco/index.html` shows which Java code the tests cover.

## How it works

```mermaid
flowchart LR
    browser["Browser<br/>React app"] -->|"JSON, /api"| app["Spring Boot<br/>one jar, one port"]
    app -->|"JPA, Flyway"| db[("PostgreSQL")]
    app -->|"VIN lookup,<br/>monthly model refresh"| vpic["NHTSA vPIC<br/>vehicle database"]
```

| Part | Built with |
| --- | --- |
| Backend | Java 21, Spring Boot 4, Spring Data JPA, Flyway, PostgreSQL 16, Maven |
| Frontend | React 19, TypeScript, React Router, Tailwind CSS, Vite |
| Tests | JUnit, Testcontainers, Vitest |

Maven builds both halves. `frontend-maven-plugin` downloads Node, runs `npm ci` and `npm run build`, and bundles the React app into `target/classes/static`, where Spring Boot serves it.

### Where things are

Java code is in `src/main/java/com/autotech`, and the React app is in `src/main/frontend/src`.

| File | What it does |
| --- | --- |
| `*/*ApiController.java` | REST endpoints the React pages call, such as `/api/invoices` and `/api/customers`. |
| `common/SecurityConfig.java` | Sign-in, sign-out and CSRF protection. Every API call needs a signed-in session. |
| `common/SpaController.java` | Returns the React app for page URLs such as `/invoices/42/edit`, so refreshing any page works. |
| `common/ApiExceptionHandler.java` | Turns validation failures into 400 responses with an `errors` map from field to message, which the forms show next to each field. |
| `vehicle/VehicleCatalogService.java` | The makes and models offered on the invoice form. |
| `vehicle/VehicleModelRefresher.java` | Adds newly released models once a month. |
| `src/main/resources/db/migration` | Flyway database migrations. |
| `src/main/frontend/src/pages` | One React component per page. `api.ts` wraps `fetch`, and `types.ts` mirrors the Java records. |

Vehicle models come from [vPIC](https://vpic.nhtsa.dot.gov/api/), the free US government vehicle database. A copy is stored in the `vehicle_model` table, so the lists work offline. Filling in a vehicle from its VIN calls vPIC directly and needs the internet.

## Running it in the shop

These commands are for the Docker setup from [Quick start](#quick-start).

| Task | Command |
| --- | --- |
| Stop (data is kept in the `autotech-db` volume) | `docker compose down` |
| Update | `git pull && docker compose up --build -d` |
| **Delete all data, permanently** | `docker compose down -v` |

`DB_USERNAME` and `DB_PASSWORD` take effect only when the database is first created. If the `autotech-db` volume already exists, for example from development, keep the values it was created with.

Repeated failed sign-ins from one address are blocked for a while.

### Opening it on other devices

The app only accepts connections from this computer, and it is served over plain HTTP. Before you change that:

- Use a long, unique `APP_PASSWORD`.
- Only do it on the shop's own private network: never on guest or shared Wi-Fi, and never forward the port from the router to the internet.
- Docker-published ports usually bypass host firewalls such as `ufw`, so don't count on one to block other devices.
- For anything beyond a trusted local network, put an HTTPS reverse proxy (for example Caddy) in front of the app.

Then change `127.0.0.1:${APP_PORT:-8080}:8080` in `compose.yaml` to `${APP_PORT:-8080}:8080` and run `docker compose up -d`.

In some Docker setups every device shows up as one address, so they share one sign-in limit. To check, fail a sign-in from a second device and look at the address logged in `docker compose logs app`.

### Putting it on a hosting service

The setup above is for one computer or a private network, not the public internet. A hosted copy needs at least:

- **Its own secrets.** Set a unique sign-in name, a long sign-in password and a different database password in the host's secret settings. Never commit them.
- **No development login.** Check that the development login is refused, and never run `./seed.sh` there.
- **HTTPS only**, with secure session cookies.
- **A private database** that only the app can reach, with automatic backups.

### Health checks

`/actuator/health`, `/actuator/health/liveness` and `/actuator/health/readiness`
