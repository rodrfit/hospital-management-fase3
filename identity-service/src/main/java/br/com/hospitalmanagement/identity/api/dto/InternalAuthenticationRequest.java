package br.com.hospitalmanagement.identity.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InternalAuthenticationRequest(
        @NotBlank @Size(max = 254) String username,
        @NotBlank String password) {

    @Override
    public String toString() {
        return "InternalAuthenticationRequest[username=" + username + ", password=[REDACTED]]";
    }
}
