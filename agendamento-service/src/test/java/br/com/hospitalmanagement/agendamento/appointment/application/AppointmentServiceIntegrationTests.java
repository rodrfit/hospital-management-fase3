package br.com.hospitalmanagement.agendamento.appointment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.hospitalmanagement.agendamento.appointment.api.dto.CreateAppointmentRequest;
import br.com.hospitalmanagement.agendamento.appointment.api.dto.UpdateAppointmentRequest;
import br.com.hospitalmanagement.agendamento.appointment.domain.AppointmentStatus;
import br.com.hospitalmanagement.agendamento.appointment.infrastructure.AppointmentRepository;
import br.com.hospitalmanagement.agendamento.messaging.OutboxEventRepository;
import br.com.hospitalmanagement.agendamento.patient.api.dto.PatientRequest;
import br.com.hospitalmanagement.agendamento.patient.application.PatientService;
import br.com.hospitalmanagement.agendamento.patient.infrastructure.PatientRepository;
import br.com.hospitalmanagement.agendamento.professional.api.dto.ProfessionalRequest;
import br.com.hospitalmanagement.agendamento.professional.application.ProfessionalService;
import br.com.hospitalmanagement.agendamento.professional.infrastructure.ProfessionalRepository;
import br.com.hospitalmanagement.agendamento.security.UserRole;
import br.com.hospitalmanagement.agendamento.shared.domain.ConflictException;
import br.com.hospitalmanagement.agendamento.appointment.application.InvalidAppointmentRequestException;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class AppointmentServiceIntegrationTests {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private PatientService patientService;

    @Autowired
    private ProfessionalService professionalService;

    @Autowired
    private AppointmentRepository appointmentRepository;

    @Autowired
    private PatientRepository patientRepository;

    @Autowired
    private ProfessionalRepository professionalRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @BeforeEach
    void clearDatabase() {
        appointmentRepository.deleteAll();
        outboxEventRepository.deleteAll();
        professionalRepository.deleteAll();
        patientRepository.deleteAll();
    }

    @Test
    void createsAppointmentAndStoresEventInOutbox() {
        var patient = patientService.create(new PatientRequest("Ana Silva", "ana@example.com", "11999990000"));
        var professional = professionalService.create(
                new ProfessionalRequest("Dr. Paulo Lima", "CRM-123", "Cardiology"));

        var appointment = appointmentService.create(new CreateAppointmentRequest(
                patient.id(), professional.id(), time("09:00"), time("10:00"), "Consultation"), UserRole.MEDICO);

        assertThat(appointment.id()).isNotNull();
        assertThat(appointment.status()).isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(appointmentRepository.findById(appointment.id())).isPresent();
        assertThat(outboxEventRepository.findAll()).hasSize(1);
        var event = outboxEventRepository.findAll().getFirst();
        assertThat(event.getRoutingKey()).isEqualTo("appointments.created");
        assertThat(event.getPayload())
                .contains("APPOINTMENT_CREATED", appointment.id().toString(),
                        patient.id().toString(), professional.id().toString())
                .doesNotContain("Ana Silva", "ana@example.com", "Dr. Paulo Lima");
    }

    @Test
    void rejectsOverlappingAppointmentForTheSameProfessional() {
        var patientOne = patientService.create(new PatientRequest("Ana Silva", "ana@example.com", "11999990000"));
        var patientTwo = patientService.create(new PatientRequest("Bruno Costa", "bruno@example.com", "11999990001"));
        var professional = professionalService.create(
                new ProfessionalRequest("Dr. Paulo Lima", "CRM-123", "Cardiology"));
        appointmentService.create(new CreateAppointmentRequest(
                patientOne.id(), professional.id(), time("09:00"), time("10:00"), null), UserRole.MEDICO);

        assertThatThrownBy(() -> appointmentService.create(new CreateAppointmentRequest(
                patientTwo.id(), professional.id(), time("09:30"), time("10:30"), null), UserRole.MEDICO))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("professional");
    }

    @Test
    void rejectsOverlappingAppointmentForTheSamePatient() {
        var patient = patientService.create(new PatientRequest("Ana Silva", "ana@example.com", "11999990000"));
        var firstProfessional = professionalService.create(
                new ProfessionalRequest("Dr. Paulo Lima", "CRM-123", "Cardiology"));
        var secondProfessional = professionalService.create(
                new ProfessionalRequest("Dra. Maria Reis", "CRM-456", "Neurology"));
        appointmentService.create(new CreateAppointmentRequest(
                patient.id(), firstProfessional.id(), time("09:00"), time("10:00"), null), UserRole.MEDICO);

        assertThatThrownBy(() -> appointmentService.create(new CreateAppointmentRequest(
                patient.id(), secondProfessional.id(), time("09:30"), time("10:30"), null), UserRole.MEDICO))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("patient");
    }

    @Test
    void allowsAdjacentAppointmentsAndDoesNotCountCancelledAppointmentsAsConflicts() {
        var patient = patientService.create(new PatientRequest("Ana Silva", "ana@example.com", "11999990000"));
        var professional = professionalService.create(
                new ProfessionalRequest("Dr. Paulo Lima", "CRM-123", "Cardiology"));
        var firstAppointment = appointmentService.create(new CreateAppointmentRequest(
                patient.id(), professional.id(), time("09:00"), time("10:00"), null), UserRole.MEDICO);

        var adjacentAppointment = appointmentService.create(new CreateAppointmentRequest(
                patient.id(), professional.id(), time("10:00"), time("11:00"), null), UserRole.MEDICO);
        var cancelled = appointmentService.update(firstAppointment.id(), new UpdateAppointmentRequest(
                patient.id(), professional.id(), time("09:00"), time("10:00"), null,
                AppointmentStatus.CANCELLED, firstAppointment.version()), UserRole.MEDICO);

        assertThat(adjacentAppointment.id()).isNotNull();
        assertThat(cancelled.status()).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(outboxEventRepository.count()).isEqualTo(3);
        assertThat(outboxEventRepository.findAll())
                .anySatisfy(event -> {
                    assertThat(event.getRoutingKey()).isEqualTo("appointments.cancelled");
                    assertThat(event.getPayload()).contains("APPOINTMENT_CANCELLED", "CANCELLED");
                });
    }

    @Test
    void rejectsPastAppointmentsAndDurationsOutsideTheAllowedRange() {
        var patient = patientService.create(new PatientRequest("Ana Silva", "ana@example.com", "11999990000"));
        var professional = professionalService.create(
                new ProfessionalRequest("Dr. Paulo Lima", "CRM-123", "Cardiology"));

        assertThatThrownBy(() -> appointmentService.create(new CreateAppointmentRequest(
                patient.id(), professional.id(), OffsetDateTime.now(ZoneOffset.UTC).minusHours(2),
                OffsetDateTime.now(ZoneOffset.UTC).minusHours(1), null), UserRole.MEDICO))
                .isInstanceOf(InvalidAppointmentRequestException.class)
                .hasMessageContaining("future");
        assertThatThrownBy(() -> appointmentService.create(new CreateAppointmentRequest(
                patient.id(), professional.id(), time("09:00"), time("09:14"), null), UserRole.MEDICO))
                .isInstanceOf(InvalidAppointmentRequestException.class)
                .hasMessageContaining("15 and 240");
        assertThatThrownBy(() -> appointmentService.create(new CreateAppointmentRequest(
                patient.id(), professional.id(), time("09:00"), time("13:01"), null), UserRole.MEDICO))
                .isInstanceOf(InvalidAppointmentRequestException.class)
                .hasMessageContaining("15 and 240");
    }

    @Test
    void rejectsInactivePatientOrProfessionalAndNonClinicalRoles() {
        var inactivePatient = patientService.create(
                new PatientRequest("Ana Silva", "ana@example.com", "11999990000", false));
        var activePatient = patientService.create(new PatientRequest("Bruno Costa", "bruno@example.com", "11999990001"));
        var activeProfessional = professionalService.create(
                new ProfessionalRequest("Dr. Paulo Lima", "CRM-123", "Cardiology"));
        var inactiveProfessional = professionalService.create(
                new ProfessionalRequest("Dra. Maria Reis", "CRM-456", "Neurology", false));

        assertThat(inactivePatient.active()).isFalse();
        assertThat(inactiveProfessional.active()).isFalse();
        assertThatThrownBy(() -> appointmentService.create(new CreateAppointmentRequest(
                inactivePatient.id(), activeProfessional.id(), time("09:00"), time("10:00"), null),
                UserRole.MEDICO))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("patient is inactive");
        assertThatThrownBy(() -> appointmentService.create(new CreateAppointmentRequest(
                activePatient.id(), inactiveProfessional.id(), time("09:00"), time("10:00"), null),
                UserRole.MEDICO))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("professional is inactive");
        assertThatThrownBy(() -> appointmentService.create(new CreateAppointmentRequest(
                activePatient.id(), activeProfessional.id(), time("09:00"), time("10:00"), null),
                UserRole.PACIENTE))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void enforcesAppointmentTransitionsAndOptimisticVersion() {
        var patient = patientService.create(new PatientRequest("Ana Silva", "ana@example.com", "11999990000"));
        var professional = professionalService.create(
                new ProfessionalRequest("Dr. Paulo Lima", "CRM-123", "Cardiology"));
        var created = appointmentService.create(new CreateAppointmentRequest(
                patient.id(), professional.id(), time("09:00"), time("10:00"), "Consultation"), UserRole.MEDICO);

        var rescheduled = appointmentService.update(created.id(), new UpdateAppointmentRequest(
                patient.id(), professional.id(), time("11:00"), time("12:00"), "Consultation",
                AppointmentStatus.SCHEDULED, created.version()), UserRole.MEDICO);
        assertThat(rescheduled.version()).isGreaterThan(created.version());

        assertThatThrownBy(() -> appointmentService.update(created.id(), new UpdateAppointmentRequest(
                patient.id(), professional.id(), time("11:00"), time("12:00"), "Consultation",
                AppointmentStatus.CANCELLED, created.version()), UserRole.MEDICO))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("another request");

        var cancelled = appointmentService.update(created.id(), new UpdateAppointmentRequest(
                patient.id(), professional.id(), time("11:00"), time("12:00"), "Consultation",
                AppointmentStatus.CANCELLED, rescheduled.version()), UserRole.MEDICO);
        assertThat(cancelled.status()).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(outboxEventRepository.findAll())
                .anySatisfy(event -> {
                    assertThat(event.getRoutingKey()).isEqualTo("appointments.cancelled");
                    assertThat(event.getPayload()).contains("APPOINTMENT_CANCELLED", "CANCELLED");
                });

        assertThatThrownBy(() -> appointmentService.update(created.id(), new UpdateAppointmentRequest(
                patient.id(), professional.id(), time("11:00"), time("12:00"), "Consultation",
                AppointmentStatus.SCHEDULED, cancelled.version()), UserRole.MEDICO))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("cannot be changed");
    }

    @Test
    void serializesConcurrentAppointmentCreationForTheSameProfessional() throws Exception {
        var patientOne = patientService.create(new PatientRequest("Ana Silva", "ana@example.com", "11999990000"));
        var patientTwo = patientService.create(new PatientRequest("Bruno Costa", "bruno@example.com", "11999990001"));
        var professional = professionalService.create(
                new ProfessionalRequest("Dr. Paulo Lima", "CRM-123", "Cardiology"));
        var barrier = new CyclicBarrier(2);
        var executor = Executors.newFixedThreadPool(2);

        try {
            var first = executor.submit(() -> tryCreateAtBarrier(barrier, patientOne.id(), professional.id()));
            var second = executor.submit(() -> tryCreateAtBarrier(barrier, patientTwo.id(), professional.id()));

            assertThat(java.util.List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        } finally {
            executor.shutdownNow();
        }

        assertThat(appointmentRepository.findAll()).hasSize(1);
        var persistedAppointment = appointmentRepository.findAll().getFirst();
        assertThat(persistedAppointment.getProfessional().getId()).isEqualTo(professional.id());
        var events = outboxEventRepository.findAll();
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getRoutingKey()).isEqualTo("appointments.created");
        assertThat(events.getFirst().getPayload())
                .contains("APPOINTMENT_CREATED", persistedAppointment.getId().toString());
    }

    private boolean tryCreateAtBarrier(CyclicBarrier barrier, java.util.UUID patientId, java.util.UUID professionalId)
            throws Exception {
        barrier.await(10, TimeUnit.SECONDS);
        try {
            appointmentService.create(new CreateAppointmentRequest(
                    patientId, professionalId, time("09:00"), time("10:00"), null), UserRole.MEDICO);
            return true;
        } catch (ConflictException exception) {
            return false;
        }
    }

    private OffsetDateTime time(String time) {
        ZoneOffset offset = ZoneOffset.ofHours(-3);
        return LocalDate.now(offset).plusDays(30).atTime(LocalTime.parse(time)).atOffset(offset);
    }
}
