package br.com.hospitalmanagement.agendamento.patient.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record PatientAssociationRequest(
        @NotNull UUID identityUserId,
        @NotBlank @Email @Size(max = 254) String email) {
}
