package br.com.hospitalmanagement.agendamento.professional.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProfessionalRequest(
        @NotBlank @Size(max = 160) String fullName,
        @NotBlank @Size(max = 40) String registrationNumber,
        @NotBlank @Size(max = 120) String specialty,
        Boolean active) {

    public ProfessionalRequest(String fullName, String registrationNumber, String specialty) {
        this(fullName, registrationNumber, specialty, null);
    }
}
