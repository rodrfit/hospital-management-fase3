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

import java.time.OffsetDateTime;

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
                patient.id(), professional.id(), time("09:00"), time("10:00"), "Consultation"));

        assertThat(appointment.id()).isNotNull();
        assertThat(appointment.status()).isEqualTo(AppointmentStatus.SCHEDULED);
        assertThat(appointmentRepository.findById(appointment.id())).isPresent();
        assertThat(outboxEventRepository.findAll()).hasSize(1);
        assertThat(outboxEventRepository.findAll().getFirst().getPayload()).contains("APPOINTMENT_CREATED");
    }

    @Test
    void rejectsOverlappingAppointmentForTheSameProfessional() {
        var patientOne = patientService.create(new PatientRequest("Ana Silva", "ana@example.com", "11999990000"));
        var patientTwo = patientService.create(new PatientRequest("Bruno Costa", "bruno@example.com", "11999990001"));
        var professional = professionalService.create(
                new ProfessionalRequest("Dr. Paulo Lima", "CRM-123", "Cardiology"));
        appointmentService.create(new CreateAppointmentRequest(
                patientOne.id(), professional.id(), time("09:00"), time("10:00"), null));

        assertThatThrownBy(() -> appointmentService.create(new CreateAppointmentRequest(
                patientTwo.id(), professional.id(), time("09:30"), time("10:30"), null)))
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
                patient.id(), firstProfessional.id(), time("09:00"), time("10:00"), null));

        assertThatThrownBy(() -> appointmentService.create(new CreateAppointmentRequest(
                patient.id(), secondProfessional.id(), time("09:30"), time("10:30"), null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("patient");
    }

    @Test
    void allowsAdjacentAppointmentsAndDoesNotCountCancelledAppointmentsAsConflicts() {
        var patient = patientService.create(new PatientRequest("Ana Silva", "ana@example.com", "11999990000"));
        var professional = professionalService.create(
                new ProfessionalRequest("Dr. Paulo Lima", "CRM-123", "Cardiology"));
        var firstAppointment = appointmentService.create(new CreateAppointmentRequest(
                patient.id(), professional.id(), time("09:00"), time("10:00"), null));

        var adjacentAppointment = appointmentService.create(new CreateAppointmentRequest(
                patient.id(), professional.id(), time("10:00"), time("11:00"), null));
        var cancelled = appointmentService.update(firstAppointment.id(), new UpdateAppointmentRequest(
                patient.id(), professional.id(), time("09:00"), time("10:00"), null,
                AppointmentStatus.CANCELLED), UserRole.MEDICO);

        assertThat(adjacentAppointment.id()).isNotNull();
        assertThat(cancelled.status()).isEqualTo(AppointmentStatus.CANCELLED);
        assertThat(outboxEventRepository.count()).isEqualTo(3);
    }

    private OffsetDateTime time(String time) {
        return OffsetDateTime.parse("2027-01-10T" + time + ":00-03:00");
    }
}
