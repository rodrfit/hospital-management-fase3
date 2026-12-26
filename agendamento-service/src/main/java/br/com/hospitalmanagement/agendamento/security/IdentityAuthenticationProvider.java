package br.com.hospitalmanagement.agendamento.security;

import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.jspecify.annotations.NonNull;

import java.util.List;

@Component
public class IdentityAuthenticationProvider implements AuthenticationProvider {

    private final IdentityAuthenticationClient identityAuthenticationClient;

    public IdentityAuthenticationProvider(IdentityAuthenticationClient identityAuthenticationClient) {
        this.identityAuthenticationClient = identityAuthenticationClient;
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        if (!(authentication.getCredentials() instanceof String password)) {
            throw new BadCredentialsException("Invalid credentials");
        }

        IdentityAuthenticationResponse response =
                identityAuthenticationClient.authenticate(authentication.getName(), password);
        if (!response.authenticated()) {
            throw new BadCredentialsException("Invalid credentials");
        }

        if (response.userId() == null
                || response.username() == null
                || !response.username().equalsIgnoreCase(authentication.getName().trim())
                || response.role() == null) {
            throw new IdentityServiceUnavailableException();
        }

        try {
            UserRole role = UserRole.valueOf(response.role());
            AuthenticatedUser principal = new AuthenticatedUser(response.userId(), response.username(), role);
            return new UsernamePasswordAuthenticationToken(
                    principal, null, List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
        } catch (IllegalArgumentException exception) {
            throw new IdentityServiceUnavailableException(exception);
        }
    }

    @Override
    public boolean supports(@NonNull Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
