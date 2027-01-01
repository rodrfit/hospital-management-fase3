package br.com.hospitalmanagement.agendamento.shared.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.hospitalmanagement.agendamento.appointment.api.dto.CreateAppointmentRequest;
import br.com.hospitalmanagement.agendamento.appointment.application.AppointmentService;
import br.com.hospitalmanagement.agendamento.appointment.domain.AppointmentStatus;
import br.com.hospitalmanagement.agendamento.appointment.infrastructure.AppointmentRepository;
import br.com.hospitalmanagement.agendamento.messaging.OutboxEventRepository;
import br.com.hospitalmanagement.agendamento.patient.api.dto.PatientRequest;
import br.com.hospitalmanagement.agendamento.patient.application.PatientService;
import br.com.hospitalmanagement.agendamento.patient.infrastructure.PatientRepository;
import br.com.hospitalmanagement.agendamento.professional.api.dto.ProfessionalRequest;
import br.com.hospitalmanagement.agendamento.professional.application.ProfessionalService;
import br.com.hospitalmanagement.agendamento.security.IdentityAuthenticationClient;
import br.com.hospitalmanagement.agendamento.security.IdentityAuthenticationResponse;
import br.com.hospitalmanagement.agendamento.security.IdentityServiceUnavailableException;
import br.com.hospitalmanagement.agendamento.security.UserRole;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.UUID;

import br.com.hospitalmanagement.agendamento.professional.infrastructure.ProfessionalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SchedulingApiIntegrationTests {

    private static final UUID DOCTOR_ID = UUID.fromString("6d28f44b-0281-4f4f-9f4e-6b4631b4aa10");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private PatientService patientService;

    @Autowired
    private ProfessionalService professionalService;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @Autowired
    private ProfessionalRepository professionalRepository;

    @Autowired
    private PatientRepository patientRepository;

    @MockitoBean
    private IdentityAuthenticationClient identityAuthenticationClient;

    @BeforeEach
    void clearDatabase() {
        appointmentRepository.deleteAll();
        outboxEventRepository.deleteAll();
        professionalRepository.deleteAll();
        patientRepository.deleteAll();
        authenticate("test-doctor", "doctor-password", DOCTOR_ID, UserRole.MEDICO);
    }

    @Test
    void requiresBasicAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/patients"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void exposesHealthEndpointWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    void returnsCentralizedValidationErrors() throws Exception {
        mockMvc.perform(post("/api/v1/patients")
                        .with(httpBasic("test-doctor", "doctor-password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "",
                                  "email": "not-an-email",
                                  "phone": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.details").isArray());
    }

    @Test
    void createsAndReturnsPatientDtos() throws Exception {
        var result = mockMvc.perform(post("/api/v1/patients")
                        .with(httpBasic("test-doctor", "doctor-password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Ana Silva",
                                  "email": "ana@example.com",
                                  "phone": "11999990000"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fullName").value("Ana Silva"))
                .andReturn();

        String location = Objects.requireNonNull(result.getResponse().getHeader("Location"));
        mockMvc.perform(get(location).with(httpBasic("test-doctor", "doctor-password")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("application/json")))
                .andExpect(jsonPath("$.email").value("ana@example.com"));
    }

    @Test
    void rejectsInvalidCredentials() throws Exception {
        when(identityAuthenticationClient.authenticate("unknown", "wrong-password"))
                .thenReturn(new IdentityAuthenticationResponse(false, null, null, null));

        mockMvc.perform(get("/api/v1/appointments").with(httpBasic("unknown", "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void returnsServiceUnavailableWhenIdentityCannotBeReached() throws Exception {
        when(identityAuthenticationClient.authenticate("offline-user", "password"))
                .thenThrow(new IdentityServiceUnavailableException(new IllegalStateException("private detail")));

        mockMvc.perform(get("/api/v1/appointments").with(httpBasic("offline-user", "password")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Identity service unavailable"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("private detail"))));
    }

    @Test
    void doctorCanCreateAndEditAppointmentReason() throws Exception {
        var fixture = createAppointment("Initial note");
        authenticate("doctor", "password", DOCTOR_ID, UserRole.MEDICO);

        mockMvc.perform(post("/api/v1/appointments")
                        .with(httpBasic("doctor", "password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson(fixture, "New consultation")))
                .andExpect(status().isCreated());

        mockMvc.perform(put("/api/v1/appointments/{id}", fixture.appointmentId())
                        .with(httpBasic("doctor", "password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson(fixture, "Updated note")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reason").value("Updated note"));
    }

    @Test
    void requiresAppointmentVersionAndRejectsStaleVersion() throws Exception {
        var fixture = createAppointment("Versioned note");
        authenticate("doctor", "password", DOCTOR_ID, UserRole.MEDICO);

        mockMvc.perform(put("/api/v1/appointments/{id}", fixture.appointmentId())
                        .with(httpBasic("doctor", "password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson(fixture, null, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));

        mockMvc.perform(put("/api/v1/appointments/{id}", fixture.appointmentId())
                        .with(httpBasic("doctor", "password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson(fixture, null, 0L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(put("/api/v1/appointments/{id}", fixture.appointmentId())
                        .with(httpBasic("doctor", "password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson(fixture, null, 0L)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void nurseCanChangeSchedulingButCannotEditAppointmentReason() throws Exception {
        var fixture = createAppointment("Protected note");
        UUID nurseId = UUID.fromString("5b85df7f-e9cf-4f17-a7c9-cc92ae71823f");
        authenticate("nurse", "password", nurseId, UserRole.ENFERMEIRO);

        mockMvc.perform(get("/api/v1/appointments").with(httpBasic("nurse", "password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        mockMvc.perform(put("/api/v1/appointments/{id}", fixture.appointmentId())
                        .with(httpBasic("nurse", "password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson(fixture, "Changed note")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Access denied"));

        mockMvc.perform(put("/api/v1/appointments/{id}", fixture.appointmentId())
                        .with(httpBasic("nurse", "password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson(fixture, null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reason").value("Protected note"));

        mockMvc.perform(post("/api/v1/appointments")
                        .with(httpBasic("nurse", "password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson(fixture, null)))
                .andExpect(status().isCreated());
    }

    @Test
    void patientCanOnlyReadAppointmentsLinkedToTheirIdentity() throws Exception {
        UUID patientIdentityId = UUID.fromString("e2bc8bc5-e2b5-48a5-b208-f8e092fc7b01");
        UUID otherIdentityId = UUID.fromString("75c1e49b-c1fc-4c85-9b47-b76c5f6df1aa");
        var ownFixture = createAppointment("Own note", patientIdentityId);
        var otherFixture = createAppointment("Other note", otherIdentityId);
        assertEquals(patientIdentityId,
                patientRepository.findById(ownFixture.patientId()).orElseThrow().getIdentityUserId());
        authenticate("patient", "password", patientIdentityId, UserRole.PACIENTE);

        mockMvc.perform(get("/api/v1/appointments").with(httpBasic("patient", "password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(ownFixture.appointmentId().toString()));

        mockMvc.perform(get("/api/v1/appointments")
                        .param("patientId", otherFixture.patientId().toString())
                        .with(httpBasic("patient", "password")))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "0"))
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/appointments/{id}", ownFixture.appointmentId())
                        .with(httpBasic("patient", "password")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/appointments/{id}", otherFixture.appointmentId())
                        .with(httpBasic("patient", "password")))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/appointments")
                        .with(httpBasic("patient", "password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson(ownFixture, "Not permitted")))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/appointments/{id}", ownFixture.appointmentId())
                        .with(httpBasic("patient", "password"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson(ownFixture, null)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/patients").with(httpBasic("patient", "password")))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotUseClinicalEndpoints() throws Exception {
        authenticate("admin", "password", UUID.randomUUID(), UserRole.ADMIN);

        mockMvc.perform(get("/api/v1/appointments").with(httpBasic("admin", "password")))
                .andExpect(status().isForbidden());
    }

    @Test
    void appointmentListSupportsFiltersAndStablePagination() throws Exception {
        var firstPatient = patientService.create(new PatientRequest("First Patient", "first@example.test", "11999990001"));
        var secondPatient = patientService.create(new PatientRequest("Second Patient", "second@example.test", "11999990002"));
        var firstProfessional = professionalService.create(
                new ProfessionalRequest("Doctor One", "REG-" + UUID.randomUUID(), "General"));
        var secondProfessional = professionalService.create(
                new ProfessionalRequest("Doctor Two", "REG-" + UUID.randomUUID(), "General"));
        OffsetDateTime startsAt = time("13:00");
        OffsetDateTime endsAt = startsAt.plusMinutes(30);
        var firstAppointment = appointmentService.create(new CreateAppointmentRequest(
                firstPatient.id(), firstProfessional.id(), startsAt, endsAt, "First"), UserRole.MEDICO);
        var secondAppointment = appointmentService.create(new CreateAppointmentRequest(
                secondPatient.id(), secondProfessional.id(), startsAt, endsAt, "Second"), UserRole.MEDICO);
        String firstIdInSortOrder = firstAppointment.id().toString()
                .compareTo(secondAppointment.id().toString()) < 0
                ? firstAppointment.id().toString()
                : secondAppointment.id().toString();
        authenticate("doctor", "password", DOCTOR_ID, UserRole.MEDICO);

        mockMvc.perform(get("/api/v1/appointments")
                        .param("page", "0")
                        .param("size", "1")
                        .param("sort", "startsAt,asc")
                        .with(httpBasic("doctor", "password")))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "2"))
                .andExpect(header().string("X-Page", "0"))
                .andExpect(header().string("X-Size", "1"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(firstIdInSortOrder));

        mockMvc.perform(get("/api/v1/appointments")
                        .param("professionalId", firstProfessional.id().toString())
                        .param("status", "SCHEDULED")
                        .param("startsAtFrom", startsAt.minusMinutes(1).toString())
                        .param("startsAtTo", startsAt.plusMinutes(31).toString())
                        .param("size", "10")
                        .with(httpBasic("doctor", "password")))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Total-Count", "1"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].professionalId").value(firstProfessional.id().toString()));

        mockMvc.perform(get("/api/v1/appointments")
                        .param("size", "101")
                        .with(httpBasic("doctor", "password")))
                .andExpect(status().isBadRequest());
    }

    private void authenticate(String username, String password, UUID userId, UserRole role) {
        when(identityAuthenticationClient.authenticate(username, password))
                .thenReturn(new IdentityAuthenticationResponse(true, userId, username, role.name()));
    }

    private AppointmentFixture createAppointment(String reason) {
        return createAppointment(reason, null);
    }

    private AppointmentFixture createAppointment(String reason, UUID identityUserId) {
        var patient = patientService.create(new PatientRequest("Patient", "patient@example.test", "11999990000"));
        if (identityUserId != null) {
            var patientEntity = patientRepository.findById(patient.id()).orElseThrow();
            patientEntity.associateIdentityUser(identityUserId);
            patientRepository.save(patientEntity);
        }
        var professional = professionalService.create(
                new ProfessionalRequest("Doctor", "REG-" + UUID.randomUUID(), "General"));
        var appointment = appointmentService.create(new CreateAppointmentRequest(
                patient.id(), professional.id(), time("09:00"), time("10:00"), reason), UserRole.MEDICO);
        return new AppointmentFixture(patient.id(), professional.id(), appointment.id());
    }

    private String createJson(AppointmentFixture fixture, String reason) {
        return """
                {
                  "patientId": "%s",
                  "professionalId": "%s",
                  "startsAt": "%s",
                  "endsAt": "%s",
                  "reason": %s
                }
                """.formatted(fixture.patientId(), fixture.professionalId(),
                time("11:00"), time("12:00"), reason == null ? "null" : "\"" + reason + "\"");
    }

    private String updateJson(AppointmentFixture fixture, String reason) {
        long version = appointmentRepository.findById(fixture.appointmentId()).orElseThrow().getVersion();
        return updateJson(fixture, reason, version);
    }

    private String updateJson(AppointmentFixture fixture, String reason, Long version) {
        return """
                {
                  "patientId": "%s",
                  "professionalId": "%s",
                  "startsAt": "%s",
                  "endsAt": "%s",
                  "reason": %s,
                  "status": "%s",
                  "version": %s
                }
                """.formatted(fixture.patientId(), fixture.professionalId(),
                time("10:00"), time("11:00"), reason == null ? "null" : "\"" + reason + "\"",
                AppointmentStatus.SCHEDULED, version == null ? "null" : version.toString());
    }

    private OffsetDateTime time(String time) {
        ZoneOffset offset = ZoneOffset.ofHours(-3);
        return LocalDate.now(offset).plusDays(30).atTime(LocalTime.parse(time)).atOffset(offset);
    }

    private record AppointmentFixture(UUID patientId, UUID professionalId, UUID appointmentId) {
    }
}
