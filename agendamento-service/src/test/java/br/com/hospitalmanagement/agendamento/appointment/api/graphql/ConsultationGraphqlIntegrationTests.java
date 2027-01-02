package br.com.hospitalmanagement.agendamento.appointment.api.graphql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.hospitalmanagement.agendamento.appointment.api.dto.CreateAppointmentRequest;
import br.com.hospitalmanagement.agendamento.appointment.api.dto.UpdateAppointmentRequest;
import br.com.hospitalmanagement.agendamento.appointment.application.AppointmentService;
import br.com.hospitalmanagement.agendamento.appointment.domain.AppointmentStatus;
import br.com.hospitalmanagement.agendamento.appointment.infrastructure.AppointmentRepository;
import br.com.hospitalmanagement.agendamento.messaging.OutboxEventRepository;
import br.com.hospitalmanagement.agendamento.patient.api.dto.PatientRequest;
import br.com.hospitalmanagement.agendamento.patient.application.PatientService;
import br.com.hospitalmanagement.agendamento.patient.domain.Patient;
import br.com.hospitalmanagement.agendamento.patient.infrastructure.PatientRepository;
import br.com.hospitalmanagement.agendamento.professional.api.dto.ProfessionalRequest;
import br.com.hospitalmanagement.agendamento.professional.application.ProfessionalAssociationService;
import br.com.hospitalmanagement.agendamento.professional.application.ProfessionalService;
import br.com.hospitalmanagement.agendamento.professional.infrastructure.ProfessionalRepository;
import br.com.hospitalmanagement.agendamento.security.IdentityAuthenticationClient;
import br.com.hospitalmanagement.agendamento.security.IdentityAuthenticationResponse;
import br.com.hospitalmanagement.agendamento.security.UserRole;
import br.com.hospitalmanagement.agendamento.shared.domain.ConflictException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ConsultationGraphqlIntegrationTests {

    private static final UUID DOCTOR_ID = UUID.fromString("10000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_DOCTOR_ID = UUID.fromString("10000000-0000-0000-0000-000000000002");
    private static final UUID PATIENT_ID = UUID.fromString("20000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_PATIENT_ID = UUID.fromString("20000000-0000-0000-0000-000000000002");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private PatientService patientService;

    @Autowired
    private ProfessionalService professionalService;

    @Autowired
    private ProfessionalAssociationService professionalAssociationService;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private ProfessionalRepository professionalRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @MockitoBean
    private IdentityAuthenticationClient identityAuthenticationClient;

    @BeforeEach
    void clearDatabase() {
        appointmentRepository.deleteAll();
        outboxEventRepository.deleteAll();
        professionalRepository.deleteAll();
        patientRepository.deleteAll();
    }

    @Test
    void doctorHistoryUpcomingAndFiltersAreScopedToTheirLinkedProfessional() throws Exception {
        var patient = patient("doctor-patient@example.test", null);
        var ownProfessional = professional("REG-GQL-OWN", DOCTOR_ID);
        var otherPatient = patient("other-doctor-patient@example.test", null);
        var otherProfessional = professional("REG-GQL-OTHER", OTHER_DOCTOR_ID);
        var completed = appointment(patient, ownProfessional.id(), "09:00", 30, true);
        var foreignCompleted = appointment(otherPatient, otherProfessional.id(), "11:00", 30, true);
        var upcoming = appointment(patient, ownProfessional.id(), "09:00", 31, false);
        authenticate("doctor@example.test", "doctor-password", DOCTOR_ID, UserRole.MEDICO);

        mockMvc.perform(graphql("""
                        query {
                          consultationHistory {
                            id patientId professionalId status startsAt
                          }
                        }
                        """, "doctor@example.test", "doctor-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consultationHistory.length()").value(1))
                .andExpect(jsonPath("$.data.consultationHistory[0].id").value(completed.id()))
                .andExpect(jsonPath("$.data.consultationHistory[0].id").value(
                        org.hamcrest.Matchers.not(foreignCompleted.id())));

        mockMvc.perform(graphql("""
                        query {
                          consultationHistory(professionalId: "%s", from: "%s", to: "%s") {
                            id status
                          }
                        }
                        """.formatted(ownProfessional.id(), completed.startsAt().minusMinutes(1),
                        completed.endsAt().plusMinutes(1)), "doctor@example.test", "doctor-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consultationHistory.length()").value(1))
                .andExpect(jsonPath("$.data.consultationHistory[0].id").value(completed.id()));

        mockMvc.perform(graphql("""
                        query {
                          consultationHistory(professionalId: "%s") { id }
                        }
                        """.formatted(otherProfessional.id()), "doctor@example.test", "doctor-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consultationHistory.length()").value(0));

        mockMvc.perform(graphql("""
                        query {
                          upcomingAppointments {
                            id status
                          }
                        }
                        """, "doctor@example.test", "doctor-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.upcomingAppointments.length()").value(1))
                .andExpect(jsonPath("$.data.upcomingAppointments[0].id").value(upcoming.id()))
                .andExpect(jsonPath("$.data.upcomingAppointments[0].status").value("SCHEDULED"));
    }

    @Test
    void patientCanOnlyReadOwnHistoryEvenWhenFilteringByAnotherPatient() throws Exception {
        var ownPatient = patient("patient@example.test", PATIENT_ID);
        var otherPatient = patient("other-patient@example.test", OTHER_PATIENT_ID);
        var professional = professional("REG-GQL-PATIENT", DOCTOR_ID);
        var own = appointment(ownPatient, professional.id(), "09:00", 30, true);
        appointment(otherPatient, professional.id(), "11:00", 30, true);
        authenticate("patient@example.test", "patient-password", PATIENT_ID, UserRole.PACIENTE);

        mockMvc.perform(graphql("""
                        query {
                          consultationHistory(patientId: "%s") { id patientId }
                        }
                        """.formatted(ownPatient.getId()), "patient@example.test", "patient-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consultationHistory.length()").value(1))
                .andExpect(jsonPath("$.data.consultationHistory[0].id").value(own.id()))
                .andExpect(jsonPath("$.data.consultationHistory[0].patientId").value(ownPatient.getId().toString()));

        mockMvc.perform(graphql("""
                        query {
                          consultationHistory(patientId: "%s") { id }
                        }
                        """.formatted(otherPatient.getId()), "patient@example.test", "patient-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consultationHistory.length()").value(0));
    }

    @Test
    void doctorWithoutProfessionalLinkCannotReadOrAnnotateConsultations() throws Exception {
        var patient = patient("unlinked-doctor-patient@example.test", null);
        var professional = professionalService.create(
                new ProfessionalRequest("Unlinked Professional", "REG-GQL-UNLINKED", "General"));
        var completed = appointment(patient, professional.id(), "09:00", 30, true);
        UUID unlinkedDoctorId = UUID.fromString("10000000-0000-0000-0000-000000000003");
        authenticate("unlinked-doctor@example.test", "doctor-password", unlinkedDoctorId, UserRole.MEDICO);

        mockMvc.perform(graphql("{ consultationHistory { id } }",
                        "unlinked-doctor@example.test", "doctor-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.consultationHistory.length()").value(0));

        mockMvc.perform(graphql("""
                        mutation {
                          recordClinicalNote(appointmentId: "%s", note: "Unauthorized") { id }
                        }
                        """.formatted(completed.id()), "unlinked-doctor@example.test", "doctor-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errors[0].message").value("Consultation not found"));
    }

    @Test
    void professionalAssociationCannotBeReassignedAcrossAccountsOrProfiles() {
        var firstProfessional = professionalService.create(
                new ProfessionalRequest("First Professional", "REG-GQL-ASSOC-1", "General"));
        professionalAssociationService.associate("REG-GQL-ASSOC-1", DOCTOR_ID);
        professionalAssociationService.associate("REG-GQL-ASSOC-1", DOCTOR_ID);

        assertThatThrownBy(() ->
                professionalAssociationService.associate("REG-GQL-ASSOC-1", OTHER_DOCTOR_ID))
                .isInstanceOf(ConflictException.class);

        professionalService.create(
                new ProfessionalRequest("Second Professional", "REG-GQL-ASSOC-2", "General"));
        assertThatThrownBy(() ->
                professionalAssociationService.associate("REG-GQL-ASSOC-2", DOCTOR_ID))
                .isInstanceOf(ConflictException.class);

        assertThat(professionalRepository.findById(firstProfessional.id()).orElseThrow().getIdentityUserId())
                .isEqualTo(DOCTOR_ID);
    }

    @Test
    void onlyLinkedDoctorCanCreateOrUpdateNotesForCompletedConsultations() throws Exception {
        var patient = patient("note-patient@example.test", PATIENT_ID);
        var ownProfessional = professional("REG-GQL-NOTE-OWN", DOCTOR_ID);
        var otherProfessional = professional("REG-GQL-NOTE-OTHER", OTHER_DOCTOR_ID);
        var ownAppointment = appointment(patient, ownProfessional.id(), "09:00", 30, true);
        var otherAppointment = appointment(patient, otherProfessional.id(), "11:00", 30, true);
        var scheduledAppointment = appointment(patient, ownProfessional.id(), "09:00", 31, false);
        authenticate("doctor@example.test", "doctor-password", DOCTOR_ID, UserRole.MEDICO);

        mockMvc.perform(graphql("""
                        mutation {
                          recordClinicalNote(appointmentId: "%s", note: "Initial clinical note") {
                            id status clinicalNote
                          }
                        }
                        """.formatted(ownAppointment.id()), "doctor@example.test", "doctor-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recordClinicalNote.clinicalNote").value("Initial clinical note"));

        mockMvc.perform(graphql("""
                        mutation {
                          recordClinicalNote(appointmentId: "%s", note: "Updated clinical note") {
                            clinicalNote
                          }
                        }
                        """.formatted(ownAppointment.id()), "doctor@example.test", "doctor-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recordClinicalNote.clinicalNote").value("Updated clinical note"));

        mockMvc.perform(graphql("""
                        mutation {
                          recordClinicalNote(appointmentId: "%s", note: "Unauthorized note") { id }
                        }
                        """.formatted(otherAppointment.id()), "doctor@example.test", "doctor-password"))
                .andExpect(status().isOk())
                        .andExpect(jsonPath("$.errors[0].message").value("Consultation not found"));

        mockMvc.perform(graphql("""
                                mutation {
                                  recordClinicalNote(appointmentId: "%s", note: "Not completed") { id }
                                }
                                """.formatted(scheduledAppointment.id()), "doctor@example.test", "doctor-password"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.errors[0].extensions.classification").value("CONFLICT"));

        authenticate("patient@example.test", "patient-password", PATIENT_ID, UserRole.PACIENTE);
        mockMvc.perform(graphql("""
                        mutation {
                          recordClinicalNote(appointmentId: "%s", note: "Unauthorized note") { id }
                        }
                        """.formatted(ownAppointment.id()), "patient@example.test", "patient-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errors").isArray());
    }

    @Test
    void graphqlRequiresAuthenticationAndPreservesAdminRestrictions() throws Exception {
        mockMvc.perform(post("/graphql")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"{ consultationHistory { id } }\"}"))
                .andExpect(status().isUnauthorized());

        UUID adminId = UUID.fromString("30000000-0000-0000-0000-000000000001");
        authenticate("admin@example.test", "admin-password", adminId, UserRole.ADMIN);
        mockMvc.perform(graphql("{ consultationHistory { id } }", "admin@example.test", "admin-password"))
                .andExpect(status().isForbidden());
    }

    private Patient patient(String email, UUID identityUserId) {
        var response = patientService.create(new PatientRequest("GraphQL Patient", email, "11999990000"));
        if (identityUserId == null) {
            return patientRepository.findById(response.id()).orElseThrow();
        }
        Patient patient = patientRepository.findById(response.id()).orElseThrow();
        patient.associateIdentityUser(identityUserId);
        return patientRepository.save(patient);
    }

    private ProfessionalResponseFixture professional(String registrationNumber, UUID identityUserId) {
        var response = professionalService.create(
                new ProfessionalRequest("GraphQL Professional", registrationNumber, "General"));
        professionalAssociationService.associate(registrationNumber, identityUserId);
        return new ProfessionalResponseFixture(response.id());
    }

    private AppointmentFixture appointment(
            Patient patient, UUID professionalId, String time, int daysAhead, boolean completed) {
        var professional = professionalRepository.findById(professionalId).orElseThrow();
        OffsetDateTime startsAt = LocalDate.now(ZoneOffset.UTC).plusDays(daysAhead)
                .atTime(LocalTime.parse(time)).atOffset(ZoneOffset.UTC);
        var appointment = appointmentService.create(
                new CreateAppointmentRequest(patient.getId(), professional.getId(),
                        startsAt, startsAt.plusMinutes(30), "GraphQL test"),
                UserRole.MEDICO);
        if (completed) {
            var updated = appointmentService.update(appointment.id(), new UpdateAppointmentRequest(
                    patient.getId(), professional.getId(), startsAt, startsAt.plusMinutes(30),
                    "GraphQL test", AppointmentStatus.COMPLETED, appointment.version()), UserRole.MEDICO);
            return new AppointmentFixture(updated.id().toString(), startsAt, startsAt.plusMinutes(30));
        }
        return new AppointmentFixture(appointment.id().toString(), startsAt, startsAt.plusMinutes(30));
    }

    private void authenticate(String username, String password, UUID userId, UserRole role) {
        when(identityAuthenticationClient.authenticate(username, password))
                .thenReturn(new IdentityAuthenticationResponse(true, userId, username, role.name()));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder graphql(
            String query, String username, String password) {
        return post("/graphql")
                .with(httpBasic(username, password))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\":\"" + query.replace("\"", "\\\"").replace("\n", " ") + "\"}");
    }

    private record ProfessionalResponseFixture(UUID id) {
    }

    private record AppointmentFixture(String id, OffsetDateTime startsAt, OffsetDateTime endsAt) {
    }
}
