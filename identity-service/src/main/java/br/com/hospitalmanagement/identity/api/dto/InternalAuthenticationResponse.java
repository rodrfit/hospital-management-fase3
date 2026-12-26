package br.com.hospitalmanagement.identity.api.dto;

import br.com.hospitalmanagement.identity.domain.IdentityUser;

import java.util.UUID;

public record InternalAuthenticationResponse(
        boolean authenticated,
        UUID userId,
        String username,
        String role) {

    public static InternalAuthenticationResponse rejected() {
        return new InternalAuthenticationResponse(false, null, null, null);
    }

    public static InternalAuthenticationResponse authenticated(IdentityUser user) {
        return new InternalAuthenticationResponse(
                true, user.getId(), user.getUsername(), user.getRole().name());
    }
}
