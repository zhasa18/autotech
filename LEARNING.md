# Learning notes

What I learned building Autotech Job Ledger, newest topics at the bottom.

## What Spring Initializr generated
- `pom.xml`: the Maven build. The `spring-boot-starter-parent` parent manages dependency versions, so most
  dependencies don't list one.
- `mvnw`, `mvnw.cmd`, `.mvn/`: the Maven Wrapper. It downloads the pinned Maven version, so Maven doesn't need
  to be installed. `mvnw.cmd` is the Windows version.
- `AutotechApplication.java`: the entry point. `@SpringBootApplication` turns on auto-configuration and
  component scanning for this package and everything below it.
- `AutotechApplicationTests.java`: one test that checks the whole application context can start.
- `compose.yaml`: a local Postgres. I changed it to Postgres 16 with a named volume.
- `.gitignore`: keeps build output (`target/`) and editor files out of Git.

Adding a dependency can change behaviour with no code: adding Spring Security put every page behind a login.
That's auto-configuration.

## Java setup
- A JRE only runs Java. A JDK also has the compiler (`javac`).
- Maven compiles with the JDK it runs on, so `JAVA_HOME` points `./mvnw` at JDK 21. `java` in my terminal can
  still be a different version because that comes from `PATH`.

## Profiles
- A profile is a named set of config. `application.yml` always loads, and `application-dev.yml` only loads when
  the `dev` profile is active.
- `spring.profiles.default: dev` applies only when no profile is set. A deployed app would set
  `SPRING_PROFILES_ACTIVE`.
- Environment-specific values, like the database connection, belong in the profile file.

## Flyway
- Flyway creates and changes the schema by running versioned SQL files from `db/migration/`, in order.
- It records what ran in `flyway_schema_history`, so each migration runs once. On the second boot it reports
  `Schema "public" is up to date`.
- It stores a checksum of each file and fails validation if an applied one changes. Never edit an applied
  migration; add a new `V2__...sql`.
- `ddl-auto: validate` means Hibernate only checks that entities match the schema. It never changes the schema.

## Docker Compose and the database
- Spring Boot's Docker Compose support starts the services in `compose.yaml` when the app runs.
- It normally sets up the connection too. The `org.springframework.boot.ignore` label stops that, so the
  connection comes from `application-dev.yml`.
- A named volume keeps data when the container is removed. `docker compose down` keeps it;
  `docker compose down -v` deletes it.
- Postgres stores its data in a different folder from version 18 on, so the volume path depends on the version.

## Testcontainers
- Tests start their own throwaway Postgres, so they use the real database engine and never touch dev data.
- `@ServiceConnection` connects the app to the container automatically, including its random port. No database
  settings are needed in tests.
- `@Transactional` on a test class rolls back after each test.

## Domain model (customer, vehicle, invoice, line item)
- `insertable = false` means the `invoice_number` column is left out of the writes, so Postgres fills it in
  from the sequence.
- The repository test calls `entityManager.clear()` before reloading to clear cached data, so the reload
  comes from the database.

## Questions to check myself
- What does `@Generated` do for `invoiceNumber`, and what breaks without it?
- Why is rounding done one line at a time, in one method, instead of on the total?
- Why is quantity a `BigDecimal` and not a `double`?
- Why is `ddl-auto` set to `validate` rather than `update`?
- What happens if I edit `V1__init.sql` after it has been applied?
- Why does the `customer` table check for blank names when the form will validate them too?
- What does `open-in-view: false` prevent?
