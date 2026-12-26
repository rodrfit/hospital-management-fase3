package br.com.hospitalmanagement.agendamento.appointment.api.dto;

import br.com.hospitalmanagement.agendamento.appointment.domain.AppointmentStatus;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.OffsetDateTime;
import java.util.UUID;

public record UpdateAppointmentRequest(
        @NotNull UUID patientId,
        @NotNull UUID professionalId,
        @NotNull OffsetDateTime startsAt,
        @NotNull OffsetDateTime endsAt,
        @Size(max = 1000) String reason,
        @NotNull AppointmentStatus status,
        @PositiveOrZero Long version) {

    public UpdateAppointmentRequest(
            UUID patientId, UUID professionalId, OffsetDateTime startsAt,
            OffsetDateTime endsAt, String reason, AppointmentStatus status) {
        this(patientId, professionalId, startsAt, endsAt, reason, status, null);
    }

    @AssertTrue(message = "endsAt must be later than startsAt")
    public boolean isTimeRangeValid() {
        return startsAt == null || endsAt == null || endsAt.isAfter(startsAt);
    }
}
