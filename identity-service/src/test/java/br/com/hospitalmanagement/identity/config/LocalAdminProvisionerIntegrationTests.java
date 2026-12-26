package br.com.hospitalmanagement.identity.config;

import br.com.hospitalmanagement.identity.domain.UserRole;
import br.com.hospitalmanagement.identity.infrastructure.IdentityUserRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:local_admin_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "app.security.require-https=false",
        "app.security.internal-username=local-test-service",
        "app.security.internal-password=local-test-service-password",
        "app.agendamento.url=http://localhost:65535",
        "BOOTSTRAP_ADMIN_USERNAME=local-admin@example.test",
        "BOOTSTRAP_ADMIN_PASSWORD=local-admin-password"
})
@ActiveProfiles("local")
class LocalAdminProvisionerIntegrationTests {

    @Autowired
    private IdentityUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void provisionsOnlyTheConfiguredAdminWithAnEncodedPassword() {
        var admin = userRepository.findByUsernameIgnoreCase("local-admin@example.test").orElseThrow();

        assertEquals(UserRole.ADMIN, admin.getRole());
        assertTrue(admin.isActive());
        assertTrue(passwordEncoder.matches("local-admin-password", admin.getPasswordHash()));
        assertEquals(1, userRepository.count());
    }
}
