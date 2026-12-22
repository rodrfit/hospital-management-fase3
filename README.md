# Hospital Management

Maven reactor containing `agendamento-service`, `identity-service`, and
`notification-service`. All services use Java 21 and Spring Boot 4.2.1.
`identity-service` validates active user credentials for the scheduling service
using BCrypt hashes; account provisioning and linking an identity to a patient
record remain ET-03 work. No ET specification documents are included yet; the
`specs/` directory is reserved for the Markdown requirements.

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
service, plus RabbitMQ. Local Compose disables HTTPS enforcement; deployments
outside local development require HTTPS. The scheduling service validates
HTTP Basic credentials through the identity service over service-authenticated
HTTP. Set the internal service credentials in `.env`; do not commit it.
`agendamento-service` applies its Flyway migrations and publishes appointment
events to a durable topic exchange. Notification event-handling business rules
are intentionally left for their own technical specification.

The scheduling API is exposed at `http://localhost:8080`; identity and
notification health endpoints are exposed on ports 8081 and 8082. All runtime
credentials are supplied through environment variables; do not commit `.env`.
