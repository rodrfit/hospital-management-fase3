package br.com.hospitalmanagement.identity.api.dto;

import br.com.hospitalmanagement.identity.domain.IdentityUser;
import br.com.hospitalmanagement.identity.domain.UserRole;

import java.util.UUID;

public record UserResponse(UUID id, String username, UserRole role, boolean active) {

    public static UserResponse from(IdentityUser user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRole(), user.isActive());
    }
}
