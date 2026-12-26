package br.com.hospitalmanagement.agendamento.appointment.api.dto;

import br.com.hospitalmanagement.agendamento.appointment.domain.Appointment;
import br.com.hospitalmanagement.agendamento.appointment.domain.AppointmentStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AppointmentResponse(
        UUID id,
        UUID patientId,
        String patientName,
        UUID professionalId,
        String professionalName,
        OffsetDateTime startsAt,
        OffsetDateTime endsAt,
        String reason,
        AppointmentStatus status,
        long version) {

    public static AppointmentResponse from(Appointment appointment) {
        return new AppointmentResponse(
                appointment.getId(),
                appointment.getPatient().getId(),
                appointment.getPatient().getFullName(),
                appointment.getProfessional().getId(),
                appointment.getProfessional().getFullName(),
                appointment.getStartsAt(),
                appointment.getEndsAt(),
                appointment.getReason(),
                appointment.getStatus(),
                appointment.getVersion());
    }
}
