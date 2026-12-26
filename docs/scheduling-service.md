# Scheduling Service

The service exposes authenticated REST endpoints under `/api/v1`. Requests and responses use DTOs; JPA entities are not serialized by the API.

## Configuration

Set `DB_PASSWORD`, `IDENTITY_SERVICE_USERNAME`, `IDENTITY_SERVICE_PASSWORD`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD` before starting the service. The default PostgreSQL database is `agendamento_db` at `localhost:5432` with username `agendamento_user`; override the URL and username with `DB_URL` and `DB_USERNAME`. `IDENTITY_SERVICE_URL` selects the internal identity endpoint. HTTPS is required by default; `APP_SECURITY_REQUIRE_HTTPS=false` is intended only for local development. `/actuator/health` is public for healthchecks. RabbitMQ settings can be overridden with `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USERNAME`, and `RABBITMQ_PASSWORD`.

The service is the `agendamento-service` module in the root Maven reactor, which uses Java 21 and Spring Boot 4.2.1. Flyway creates the scheduling schema and the optional identity-to-patient association from `src/main/resources/db/migration`; Hibernate validates rather than modifies the schema. `infra/docker-compose.yml` runs this service with its own PostgreSQL instance, the identity service, and RabbitMQ.

## API

HTTP Basic credentials are validated by `identity-service` over its internal authenticated endpoint. The service uses a stateless security context; failed identity communication returns `503` and never grants access. Identity-managed `PACIENTE` accounts are associated by `identity-service` through the authenticated `/internal/v1/patient-associations` endpoint. That endpoint only links an existing, uniquely matched patient email; it cannot create or arbitrarily select a patient. Passwords are stored as BCrypt hashes in identity storage. Credentials are not logged.

All `/api/v1` endpoints require HTTP Basic authentication and are restricted to `MEDICO` and/or `ENFERMEIRO`, except appointments:

| Appointment operation | Allowed roles |
| --- | --- |
| List and view | `MEDICO`, `ENFERMEIRO`, `PACIENTE` |
| Create and update | `MEDICO`, `ENFERMEIRO` |

Patient appointment reads are filtered by the identity UUID linked to the appointment's patient record. A missing or mismatched link is denied (an individual appointment returns `404`); a patient cannot supply or override this identity. `ENFERMEIRO` can update scheduling fields but cannot change the existing `reason` note. `ADMIN` is not granted clinical endpoints. Patient and professional registry endpoints are limited to `MEDICO` and `ENFERMEIRO`.

Authentication failures return `401`, insufficient role returns `403`, hidden or missing patient appointments return `404`, and an unavailable identity service returns a generic `503` without upstream details. The health endpoint remains unauthenticated.

| Resource | Endpoints |
| --- | --- |
| Patients | `POST`, `GET` on `/api/v1/patients`; `GET`, `PUT`, `DELETE` on `/api/v1/patients/{id}` |
| Professionals | `POST`, `GET` on `/api/v1/professionals`; `GET`, `PUT`, `DELETE` on `/api/v1/professionals/{id}` |
| Appointments | `POST`, `GET` on `/api/v1/appointments`; `GET`, `PUT` on `/api/v1/appointments/{id}` |

Patient requests require `fullName`, `email`, and `phone`. Professional requests require `fullName`, `registrationNumber`, and `specialty`; registration numbers are unique. Appointment creation requires `patientId`, `professionalId`, `startsAt`, and `endsAt`, with optional `reason`. Times are ISO-8601 offset date-times. Updates also require `status` (`SCHEDULED`, `CANCELLED`, or `COMPLETED`).

Scheduled appointments cannot overlap for either the patient or professional. End times must be later than start times; adjacent appointments are allowed. Cancelled and completed appointments do not block a time slot. Appointment cancellation is performed by updating its status; appointments are not physically deleted. Invalid data returns `400`, missing resources return `404`, and scheduling or uniqueness conflicts return `409` using the shared `ApiErrorResponse` shape.

## RabbitMQ events

Appointment creation and updates are written to the PostgreSQL outbox in the same transaction as the appointment. The scheduled publisher sends JSON messages through the durable topic exchange `scheduling.appointment.events` using routing keys `appointments.created` and `appointments.updated`; correlated publisher confirms and mandatory returns are enabled. The event includes appointment, patient, professional, status, and time details needed by downstream consumers. Delivery is at-least-once, so consumers should deduplicate by `eventId`.

## Tests

The `test` profile uses an in-memory H2 database and disables Flyway and the background outbox publisher. From the repository root, run the full reactor with `./mvnw clean verify` (Windows: `mvnw.cmd clean verify`), or target this module with `./mvnw -pl agendamento-service test` (Windows: `mvnw.cmd -pl agendamento-service test`).
