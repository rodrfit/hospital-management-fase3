package br.com.hospitalmanagement.agendamento.appointment.api.graphql;

import br.com.hospitalmanagement.agendamento.appointment.domain.Appointment;

public record ConsultationView(
        String id,
        String patientId,
        String professionalId,
        String startsAt,
        String endsAt,
        String status,
        String clinicalNote) {

    public static ConsultationView from(Appointment appointment) {
        return new ConsultationView(
                appointment.getId().toString(),
                appointment.getPatient().getId().toString(),
                appointment.getProfessional().getId().toString(),
                appointment.getStartsAt().toString(),
                appointment.getEndsAt().toString(),
                appointment.getStatus().name(),
                appointment.getClinicalNote());
    }
}
