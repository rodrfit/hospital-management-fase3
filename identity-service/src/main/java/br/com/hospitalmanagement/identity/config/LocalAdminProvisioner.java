package br.com.hospitalmanagement.identity.config;

import br.com.hospitalmanagement.identity.api.dto.CreateUserRequest;
import br.com.hospitalmanagement.identity.application.PasswordPolicy;
import br.com.hospitalmanagement.identity.domain.IdentityUser;
import br.com.hospitalmanagement.identity.domain.UserRole;
import br.com.hospitalmanagement.identity.infrastructure.IdentityUserRepository;

import jakarta.validation.Validator;

import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
@Profile("local")
public class LocalAdminProvisioner implements ApplicationRunner {

    private final IdentityUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Validator validator;
    private final String username;
    private final String password;

    public LocalAdminProvisioner(
            IdentityUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            Validator validator,
            @Value("${app.bootstrap-admin.username}") String username,
            @Value("${app.bootstrap-admin.password}") String password) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.validator = validator;
        this.username = username.trim().toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    public void run(@NonNull ApplicationArguments args) {
        if (!validator.validate(new CreateUserRequest(username, password, UserRole.ADMIN)).isEmpty()
                || PasswordPolicy.exceedsBcryptLimit(password)) {
            throw new IllegalStateException("Local bootstrap admin credentials are invalid.");
        }

        var existingUser = userRepository.findByUsernameIgnoreCase(username);
        if (existingUser.isPresent()) {
            if (existingUser.get().getRole() != UserRole.ADMIN) {
                throw new IllegalStateException("Bootstrap admin username belongs to a non-admin user.");
            }
            return;
        }

        userRepository.saveAndFlush(new IdentityUser(
                username, passwordEncoder.encode(password), UserRole.ADMIN, true));
    }
}
