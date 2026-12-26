package br.com.hospitalmanagement.agendamento.patient.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PatientRequest(
        @NotBlank @Size(max = 160) String fullName,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 30) String phone,
        Boolean active) {

    public PatientRequest(String fullName, String email, String phone) {
        this(fullName, email, phone, null);
    }
}
