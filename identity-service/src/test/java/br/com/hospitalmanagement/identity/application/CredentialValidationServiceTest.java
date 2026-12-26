package br.com.hospitalmanagement.identity.application;

import br.com.hospitalmanagement.identity.domain.IdentityUser;
import br.com.hospitalmanagement.identity.domain.UserRole;
import br.com.hospitalmanagement.identity.infrastructure.IdentityUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CredentialValidationServiceTest {

    private final IdentityUserRepository repository = mock(IdentityUserRepository.class);
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
    private CredentialValidationService service;
    private IdentityUser activeUser;

    @BeforeEach
    void setUp() {
        service = new CredentialValidationService(repository, passwordEncoder);
        activeUser = new IdentityUser("doctor", passwordEncoder.encode("correct-password"), UserRole.MEDICO, true);
    }

    @Test
    void acceptsValidActiveCredentialsWithBcryptHash() {
        when(repository.findByUsernameIgnoreCase("doctor")).thenReturn(Optional.of(activeUser));

        var result = service.authenticate("doctor", "correct-password");

        assertTrue(result.authenticated());
        assertNotEquals("correct-password", activeUser.getPasswordHash());
        assertTrue(passwordEncoder.matches("correct-password", activeUser.getPasswordHash()));
    }

    @Test
    void rejectsIncorrectPassword() {
        when(repository.findByUsernameIgnoreCase("doctor")).thenReturn(Optional.of(activeUser));

        assertFalse(service.authenticate("doctor", "incorrect-password").authenticated());
    }

    @Test
    void rejectsInactiveUserEvenWhenPasswordMatches() {
        IdentityUser inactiveUser =
                new IdentityUser("inactive", passwordEncoder.encode("correct-password"), UserRole.PACIENTE, false);
        when(repository.findByUsernameIgnoreCase("inactive")).thenReturn(Optional.of(inactiveUser));

        assertFalse(service.authenticate("inactive", "correct-password").authenticated());
    }

    @Test
    void rejectsUnknownUser() {
        when(repository.findByUsernameIgnoreCase("unknown")).thenReturn(Optional.empty());

        assertFalse(service.authenticate("unknown", "any-password").authenticated());
    }
}
