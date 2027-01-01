package br.com.hospitalmanagement.agendamento.messaging;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Event contract published for appointment lifecycle changes. */
public record AppointmentEvent(
        UUID eventId,
        String eventType,
        Instant occurredAt,
        UUID appointmentId,
        UUID patientId,
        UUID professionalId,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        String status) {
}
