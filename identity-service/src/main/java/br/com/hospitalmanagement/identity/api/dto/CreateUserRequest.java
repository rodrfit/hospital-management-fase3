package br.com.hospitalmanagement.identity.api.dto;

import br.com.hospitalmanagement.identity.domain.UserRole;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Size;

import org.jspecify.annotations.NonNull;

public record CreateUserRequest(
        @NotBlank @Email @Size(max = 254) String username,
        @NotBlank @Size(min = 12, max = 72) String password,
        @NotNull UserRole role,
        @Size(max = 40) String professionalRegistrationNumber) {

    public CreateUserRequest(String username, String password, UserRole role) {
        this(username, password, role, null);
    }

    @Override
    public @NonNull String toString() {
        return "CreateUserRequest[username=" + username + ", password=******, role=" + role + "]";
    }
}
