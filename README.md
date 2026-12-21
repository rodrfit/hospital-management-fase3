# Hospital Management

Maven reactor containing the existing `agendamento-service` plus the initial
`identity-service` and `notification-service` application shells. All services
use Java 21 and Spring Boot 4.2.1. No ET specification documents are included
yet; the `specs/` directory is reserved for the Markdown requirements.

## Build and tests

Run `mvnw.cmd clean verify` on Windows or `./mvnw clean verify` on Linux/macOS.
The existing scheduling API and integration tests remain in
`agendamento-service/src/test`.

## Local Compose environment

Copy `.env.example` to `.env`, replace the local-only values, then run:

```shell
docker compose -f infra/docker-compose.yml up --build
```

Compose provisions a separate PostgreSQL instance and database for each
service, plus RabbitMQ. `agendamento-service` applies its Flyway migration and
publishes appointment events to a durable topic exchange. The notification
module declares durable queues bound to the existing `appointments.created`
and `appointments.updated` routing keys; event-handling business rules are
intentionally left for its own technical specification.

The scheduling API is exposed at `http://localhost:8080`; identity and
notification health endpoints are exposed on ports 8081 and 8082. All runtime
credentials are supplied through environment variables; do not commit `.env`.
