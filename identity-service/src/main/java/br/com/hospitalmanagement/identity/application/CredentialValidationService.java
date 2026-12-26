package br.com.hospitalmanagement.identity.application;

import br.com.hospitalmanagement.identity.api.dto.InternalAuthenticationResponse;
import br.com.hospitalmanagement.identity.domain.IdentityUser;
import br.com.hospitalmanagement.identity.infrastructure.IdentityUserRepository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class CredentialValidationService {

    private final IdentityUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String dummyPasswordHash;

    public CredentialValidationService(IdentityUserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    public InternalAuthenticationResponse authenticate(String username, String password) {
        Optional<IdentityUser> candidate = userRepository.findByUsernameIgnoreCase(username.trim());
        String passwordHash = candidate.map(IdentityUser::getPasswordHash).orElse(dummyPasswordHash);
        boolean passwordMatches = passwordEncoder.matches(password, passwordHash);

        if (candidate.isEmpty() || !candidate.get().isActive() || !passwordMatches) {
            return InternalAuthenticationResponse.rejected();
        }

        return InternalAuthenticationResponse.authenticated(candidate.get());
    }
}
