package br.com.hospitalmanagement.agendamento.professional.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ProfessionalAssociationRequest(
        @NotNull UUID identityUserId,
        @NotBlank @Size(max = 40) String registrationNumber) {
}
