# Identity Service

The identity service uses stateless HTTP Basic authentication and BCrypt password hashes. Usernames are e-mail addresses and are normalized to lowercase. Passwords and hashes are never included in API responses.

## Endpoints

| Method | Path | Access |
| --- | --- | --- |
| `POST` | `/api/v1/users` | `ADMIN` |
| `GET` | `/api/v1/users` | `ADMIN`; accepts `page`, `size`, and `sort` |
| `GET` | `/api/v1/users/{id}` | `ADMIN` |
| `PATCH` | `/api/v1/users/{id}/status` | `ADMIN` |
| `PUT` | `/api/v1/users/{id}/password` | `ADMIN` |
| `GET` | `/api/v1/me` | Authenticated account only |

Supported roles are `ADMIN`, `MEDICO`, `ENFERMEIRO`, and `PACIENTE`. Creating a `PACIENTE` account requires one existing scheduling patient with the same e-mail. The identity service sends this association over HTTP Basic to `agendamento-service`; it fails closed if no unique, unassociated patient exists or the scheduling service is unavailable. A `MEDICO` account can be linked by including the existing professional's `professionalRegistrationNumber`; the scheduling service enforces a one-to-one identity association. This link is required for GraphQL consultation history and clinical-note access.

## Local admin bootstrap

The `local` Spring profile provisions an initial admin only when the configured username is not already present. Set `BOOTSTRAP_ADMIN_USERNAME` and `BOOTSTRAP_ADMIN_PASSWORD` to non-placeholder local values. The profile has no built-in credentials. Docker Compose activates this profile; other environments do not.

The identity database uses Flyway. New schema changes belong in a new migration; previously applied migrations are not edited. `AGENDAMENTO_SERVICE_URL` configures the authenticated internal association client and defaults to `http://localhost:8080` for local development. Outside local development, point it to the scheduling service's HTTPS endpoint.
