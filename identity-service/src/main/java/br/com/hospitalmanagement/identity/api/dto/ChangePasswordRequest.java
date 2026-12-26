package br.com.hospitalmanagement.identity.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.NonNull;

public record ChangePasswordRequest(
        @NotBlank @Size(min = 12, max = 72) String newPassword) {

    @Override
    public @NonNull String toString() {
        return "ChangePasswordRequest[newPassword=******]";
    }
}
