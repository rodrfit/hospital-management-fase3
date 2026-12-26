package br.com.hospitalmanagement.agendamento.patient.api.dto;

import br.com.hospitalmanagement.agendamento.patient.domain.Patient;

import java.util.UUID;

public record PatientResponse(UUID id, String fullName, String email, String phone, boolean active) {

    public static PatientResponse from(Patient patient) {
        return new PatientResponse(patient.getId(), patient.getFullName(), patient.getEmail(), patient.getPhone(),
                patient.isActive());
    }
}
