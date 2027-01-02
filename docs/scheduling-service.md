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

Patient appointment reads are filtered by the identity UUID linked to the appointment's patient record. A missing or mismatched link is denied (an individual appointment returns `404`); a patient cannot supply or override this identity, including through list filters. `ENFERMEIRO` can update scheduling fields but cannot change the appointment `reason`; it is not a clinical-annotations field. `ADMIN` is not granted clinical endpoints. Patient and professional registry endpoints are limited to `MEDICO` and `ENFERMEIRO`, and appointment permissions are also checked in the service layer.

Authentication failures return `401`, insufficient role returns `403`, hidden or missing patient appointments return `404`, and an unavailable identity service returns a generic `503` without upstream details. The health endpoint remains unauthenticated.

| Resource | Endpoints |
| --- | --- |
| Patients | `POST`, `GET` on `/api/v1/patients`; `GET`, `PUT`, `DELETE` on `/api/v1/patients/{id}` |
| Professionals | `POST`, `GET` on `/api/v1/professionals`; `GET`, `PUT`, `DELETE` on `/api/v1/professionals/{id}` |
| Appointments | `POST`, `GET` on `/api/v1/appointments`; `GET`, `PUT` on `/api/v1/appointments/{id}` |

Patient requests require `fullName`, `email`, and `phone`; professional requests require `fullName`, `registrationNumber`, and `specialty`, and registration numbers are unique. Both accept optional `active`, which defaults to `true` on creation and changes only when supplied on update. Inactive patients and professionals cannot be used for scheduled appointments.

Appointment creation requires `patientId`, `professionalId`, `startsAt`, and `endsAt`, with optional `reason`. Times are ISO-8601 offset date-times. Starts must be in the future and duration must be from 15 to 240 minutes. Scheduled appointments cannot overlap for either the patient or professional; adjacent appointments are allowed. Concurrent scheduling is serialized on the patient and professional records. Updates include `status` (`SCHEDULED`, `CANCELLED`, or `COMPLETED`); only `SCHEDULED` appointments can be changed, and terminal status transitions cannot reschedule the appointment. Cancelled and completed appointments do not block a time slot.

`GET /api/v1/appointments` accepts `page` (default `0`), `size` (default `20`, maximum `100`), `sort` (default `startsAt,asc` with `id,asc` as a tie-breaker), and filters `patientId`, `professionalId`, `status`, `startsAtFrom`, and `startsAtTo`. The JSON body remains an array for compatibility; `X-Total-Count`, `X-Page`, `X-Size`, and `X-Total-Pages` provide pagination metadata. Appointment responses include `version`; updates must include the observed version. A missing version returns `400`, while stale or concurrent updates return `409`. Invalid data returns `400`, missing resources return `404`, and scheduling or uniqueness conflicts return `409` using the shared `ApiErrorResponse` shape.

## RabbitMQ events

Appointment creation, updates, and cancellations are written to the PostgreSQL outbox in the same transaction as the appointment. The scheduled publisher sends JSON messages through the durable topic exchange `scheduling.appointment.events` using routing keys `appointments.created`, `appointments.updated`, and `appointments.cancelled`; correlated publisher confirms and mandatory returns are enabled. Events carry appointment, patient, and professional identifiers plus status and time details, without names, email addresses, or clinical reasons. Delivery is at-least-once, so consumers should deduplicate by `eventId`.

## Tests

The `test` profile uses an in-memory H2 database and disables Flyway and the background outbox publisher. From the repository root, run the full reactor with `./mvnw clean verify` (Windows: `mvnw.cmd clean verify`), or target this module with `./mvnw -pl agendamento-service test` (Windows: `mvnw.cmd -pl agendamento-service test`).

## GraphQL consultation history

The authenticated GraphQL endpoint is `POST /graphql` and uses the same HTTP Basic credentials and identity-service validation as REST. A `MEDICO` identity must be linked to an existing professional record during account provisioning: send that record's `professionalRegistrationNumber` in the identity service's `POST /api/v1/users` request. Patients are scoped to their identity-linked patient record; physicians are scoped to their linked professional record. `ENFERMEIRO` and `ADMIN` do not have GraphQL consultation access, consistent with the clinical-data restrictions.

History returns only `COMPLETED` consultations; future appointments return only `SCHEDULED` appointments starting in the future. Both queries accept optional `patientId`, `professionalId`, `from`, and `to` filters (ISO-8601 offset date-time strings). Identity scoping is always applied on the server, so a filter cannot expand access. Only the linked physician may record or update a clinical note, and only after the appointment is completed.

```graphql
query {
  consultationHistory(from: "2027-01-01T00:00:00Z", to: "2027-02-01T00:00:00Z") {
    id
    patientId
    professionalId
    startsAt
    status
    clinicalNote
  }
}
```

```graphql
query {
  upcomingAppointments(patientId: "patient-uuid") {
    id
    professionalId
    startsAt
    endsAt
    status
  }
}
```

```graphql
mutation {
  recordClinicalNote(appointmentId: "appointment-uuid", note: "Clinical progress note") {
    id
    status
    clinicalNote
  }
}
```
