package br.com.hospitalmanagement.agendamento.security;

import org.springframework.security.core.AuthenticatedPrincipal;

import java.util.UUID;

public record AuthenticatedUser(UUID id, String username, UserRole role) implements AuthenticatedPrincipal {

    @Override
    public String getName() {
        return username;
    }
}
