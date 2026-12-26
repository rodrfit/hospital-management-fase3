package br.com.hospitalmanagement.agendamento.professional.api.dto;

import br.com.hospitalmanagement.agendamento.professional.domain.Professional;

import java.util.UUID;

public record ProfessionalResponse(
        UUID id, String fullName, String registrationNumber, String specialty, boolean active) {

    public static ProfessionalResponse from(Professional professional) {
        return new ProfessionalResponse(professional.getId(), professional.getFullName(),
                professional.getRegistrationNumber(), professional.getSpecialty(), professional.isActive());
    }
}
