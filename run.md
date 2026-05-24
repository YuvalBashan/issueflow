# Running IssueFlow

## Prerequisites

- Java 21
- Maven (or use the included `./mvnw` wrapper — no separate install needed)
- Docker (for the PostgreSQL database)

## Install dependencies

```bash
./mvnw dependency:resolve
```

## Start the database

```bash
docker compose up -d
```

## Build the project

```bash
./mvnw clean package -DskipTests
```

## Run the application

```bash
./mvnw spring-boot:run
```

The app starts on port `8080`.

## Run the tests

> Tests use H2 in-memory and do not require Docker.

```bash
./mvnw test
```

## Run a single test class

```bash
./mvnw test -Dtest=TicketServiceTest
```

## Environment / config

| Setting | Value |
|---------|-------|
| DB host | `localhost:5432` |
| DB name | `issueflow` |
| DB username | `issueflow` |
| DB password | `issueflow` |

Runtime config lives in `src/main/resources/application.yaml`.
Test config lives in `src/test/resources/application.yaml` (H2 in-memory, `MODE=PostgreSQL`).
