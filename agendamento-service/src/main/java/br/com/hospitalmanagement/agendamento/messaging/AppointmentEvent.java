package br.com.hospitalmanagement.agendamento.messaging;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Event contract published for appointment creation and updates.
 */
public record AppointmentEvent(
        UUID eventId,
        String eventType,
        Instant occurredAt,
        UUID appointmentId,
        UUID patientId,
        String patientName,
        String patientEmail,
        UUID professionalId,
        String professionalName,
        String professionalSpecialty,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        String status) {
}
