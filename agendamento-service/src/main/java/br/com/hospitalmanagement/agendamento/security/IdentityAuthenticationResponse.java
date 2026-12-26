package br.com.hospitalmanagement.agendamento.security;

import java.util.UUID;

public record IdentityAuthenticationResponse(
        boolean authenticated,
        UUID userId,
        String username,
        String role) {
}
