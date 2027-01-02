package br.com.hospitalmanagement.identity.api;

import br.com.hospitalmanagement.identity.domain.IdentityUser;
import br.com.hospitalmanagement.identity.domain.UserRole;
import br.com.hospitalmanagement.identity.application.ProfessionalAssociationClient;
import br.com.hospitalmanagement.identity.infrastructure.IdentityUserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UserManagementIntegrationTests {

    private static final String ADMIN_USERNAME = "admin@example.test";
    private static final String ADMIN_PASSWORD = "admin-test-password";
    private static final String DOCTOR_USERNAME = "doctor@example.test";
    private static final String DOCTOR_PASSWORD = "doctor-test-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IdentityUserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private ProfessionalAssociationClient professionalAssociationClient;

    private IdentityUser doctor;

    @BeforeEach
    void setUpUsers() {
        userRepository.deleteAll();
        userRepository.save(new IdentityUser(
                ADMIN_USERNAME, passwordEncoder.encode(ADMIN_PASSWORD), UserRole.ADMIN, true));
        doctor = userRepository.save(new IdentityUser(
                DOCTOR_USERNAME, passwordEncoder.encode(DOCTOR_PASSWORD), UserRole.MEDICO, true));
    }

    @Test
    void adminCanCreateUsersWithoutReturningPasswordMaterial() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .with(httpBasic(ADMIN_USERNAME, ADMIN_PASSWORD))
                        .contentType("application/json")
                        .content("""
                                {
                                  "username": "NEW-DOCTOR@example.test",
                                  "password": "new-doctor-password",
                                  "role": "MEDICO"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.username").value("new-doctor@example.test"))
                .andExpect(jsonPath("$.role").value("MEDICO"))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void adminCanLinkDoctorAccountToProfessionalRegistration() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .with(httpBasic(ADMIN_USERNAME, ADMIN_PASSWORD))
                        .contentType("application/json")
                        .content("""
                                {
                                  "username": "linked-doctor@example.test",
                                  "password": "linked-doctor-password",
                                  "role": "MEDICO",
                                  "professionalRegistrationNumber": "CRM-LINK-01"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("MEDICO"))
                .andExpect(jsonPath("$.professionalRegistrationNumber").doesNotExist());

        verify(professionalAssociationClient).associate(any(UUID.class), eq("CRM-LINK-01"));
    }

    @Test
    void adminCanListAndReadUsersWithPagination() throws Exception {
        mockMvc.perform(get("/api/v1/users?page=0&size=1")
                        .with(httpBasic(ADMIN_USERNAME, ADMIN_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.totalElements").value(2));

        mockMvc.perform(get("/api/v1/users/{id}", doctor.getId())
                        .with(httpBasic(ADMIN_USERNAME, ADMIN_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(DOCTOR_USERNAME))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void onlyAdminCanUseAdministrativeEndpointsAndMeIsScopedToCredentials() throws Exception {
        mockMvc.perform(get("/api/v1/users"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/users").with(httpBasic(DOCTOR_USERNAME, DOCTOR_PASSWORD)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/me").with(httpBasic(DOCTOR_USERNAME, DOCTOR_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(doctor.getId().toString()))
                .andExpect(jsonPath("$.username").value(DOCTOR_USERNAME))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void statusAndPasswordChangesTakeEffectForHttpBasicAuthentication() throws Exception {
        mockMvc.perform(patch("/api/v1/users/{id}/status", doctor.getId())
                        .with(httpBasic(ADMIN_USERNAME, ADMIN_PASSWORD))
                        .contentType("application/json")
                        .content("""
                                {"active":false}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/v1/me").with(httpBasic(DOCTOR_USERNAME, DOCTOR_PASSWORD)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch("/api/v1/users/{id}/status", doctor.getId())
                        .with(httpBasic(ADMIN_USERNAME, ADMIN_PASSWORD))
                        .contentType("application/json")
                        .content("""
                                {"active":true}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/users/{id}/password", doctor.getId())
                        .with(httpBasic(ADMIN_USERNAME, ADMIN_PASSWORD))
                        .contentType("application/json")
                        .content("""
                                {"newPassword":"doctor-new-password"}
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/me").with(httpBasic(DOCTOR_USERNAME, DOCTOR_PASSWORD)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/me").with(httpBasic(DOCTOR_USERNAME, "doctor-new-password")))
                .andExpect(status().isOk());
    }

    @Test
    void usernamesAreCaseInsensitiveAndInputIsValidated() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .with(httpBasic(ADMIN_USERNAME, ADMIN_PASSWORD))
                        .contentType("application/json")
                        .content("""
                                {
                                  "username": "DOCTOR@example.test",
                                  "password": "another-doctor-password",
                                  "role": "MEDICO"
                                }
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/v1/users")
                        .with(httpBasic(ADMIN_USERNAME, ADMIN_PASSWORD))
                        .contentType("application/json")
                        .content("""
                                {
                                  "username": "not-an-email",
                                  "password": "another-doctor-password",
                                  "role": "MEDICO"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsPasswordsThatExceedBcryptsUtf8Limit() throws Exception {
        String longUtf8Password = "\u00e9".repeat(40);

        mockMvc.perform(post("/api/v1/users")
                        .with(httpBasic(ADMIN_USERNAME, ADMIN_PASSWORD))
                        .contentType("application/json")
                        .content("""
                                {
                                  "username": "long-password@example.test",
                                  "password": "%s",
                                  "role": "MEDICO"
                                }
                                """.formatted(longUtf8Password)))
                .andExpect(status().isBadRequest());
    }
}
