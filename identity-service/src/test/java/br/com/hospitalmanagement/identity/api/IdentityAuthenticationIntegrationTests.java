package br.com.hospitalmanagement.identity.api;

import br.com.hospitalmanagement.identity.domain.IdentityUser;
import br.com.hospitalmanagement.identity.domain.UserRole;
import br.com.hospitalmanagement.identity.infrastructure.IdentityUserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class IdentityAuthenticationIntegrationTests {

    private static final String SERVICE_USERNAME = "identity-test-service";
    private static final String SERVICE_PASSWORD = "service-test-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IdentityUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void storeTestAccounts() {
        userRepository.deleteAll();
        userRepository.save(new IdentityUser(
                "doctor@example.test", passwordEncoder.encode("doctor-password"), UserRole.MEDICO, true));
        userRepository.save(new IdentityUser(
                "inactive@example.test", passwordEncoder.encode("patient-password"), UserRole.PACIENTE, false));
    }

    @Test
    void internalCredentialValidationRequiresServiceCredentials() throws Exception {
        mockMvc.perform(post("/internal/v1/authenticate")
                        .contentType("application/json")
                        .content("""
                                {"username":"doctor@example.test","password":"doctor-password"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsIncorrectServiceCredentials() throws Exception {
        mockMvc.perform(post("/internal/v1/authenticate")
                        .with(httpBasic(SERVICE_USERNAME, "wrong-service-password"))
                        .contentType("application/json")
                        .content("""
                                {"username":"doctor@example.test","password":"doctor-password"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void validatesActiveCredentialsAndReturnsOnlyIdentityAndRole() throws Exception {
        mockMvc.perform(post("/internal/v1/authenticate")
                        .with(httpBasic(SERVICE_USERNAME, SERVICE_PASSWORD))
                        .contentType("application/json")
                        .content("""
                                {"username":"doctor@example.test","password":"doctor-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.username").value("doctor@example.test"))
                .andExpect(jsonPath("$.role").value("MEDICO"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void rejectsInvalidAndInactiveCredentialsWithoutSensitiveDetails() throws Exception {
        mockMvc.perform(post("/internal/v1/authenticate")
                        .with(httpBasic(SERVICE_USERNAME, SERVICE_PASSWORD))
                        .contentType("application/json")
                        .content("""
                                {"username":"doctor@example.test","password":"wrong"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.username").doesNotExist());

        mockMvc.perform(post("/internal/v1/authenticate")
                        .with(httpBasic(SERVICE_USERNAME, SERVICE_PASSWORD))
                        .contentType("application/json")
                        .content("""
                                {"username":"inactive@example.test","password":"patient-password"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(false))
                .andExpect(jsonPath("$.userId").doesNotExist());
    }

    @Test
    void healthEndpointDoesNotRequireAuthentication() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }
}
