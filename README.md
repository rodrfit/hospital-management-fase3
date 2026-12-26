# Hospital Management

Maven reactor containing `agendamento-service`, `identity-service`, and
`notification-service`. All services use Java 21 and Spring Boot 4.2.1.
`identity-service` validates active user credentials for the scheduling service
using BCrypt hashes and provides admin-managed user accounts. Patient accounts
are linked to existing patient records by matching the account email through an
authenticated internal endpoint; the scheduling service never creates a
duplicate patient during linking.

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
service, plus RabbitMQ. It activates the identity service's `local` profile and
requires `BOOTSTRAP_ADMIN_USERNAME` and `BOOTSTRAP_ADMIN_PASSWORD` in `.env` to
create the initial admin account once. Local Compose disables HTTPS enforcement;
deployments outside local development require HTTPS. Both service-to-service
calls use HTTP Basic credentials. Set the internal service credentials in
`.env`; do not commit it.
`agendamento-service` applies its Flyway migrations and publishes appointment
events to a durable topic exchange. Notification event-handling business rules
are intentionally left for their own technical specification.

The scheduling API is exposed at `http://localhost:8080`; identity and
notification health endpoints are exposed on ports 8081 and 8082. All runtime
credentials are supplied through environment variables; do not commit `.env`.
