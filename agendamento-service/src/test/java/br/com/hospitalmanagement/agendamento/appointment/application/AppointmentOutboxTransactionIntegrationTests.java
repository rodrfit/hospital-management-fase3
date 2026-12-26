package br.com.hospitalmanagement.agendamento.appointment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import br.com.hospitalmanagement.agendamento.appointment.api.dto.CreateAppointmentRequest;
import br.com.hospitalmanagement.agendamento.appointment.infrastructure.AppointmentRepository;
import br.com.hospitalmanagement.agendamento.messaging.AppointmentEvent;
import br.com.hospitalmanagement.agendamento.messaging.OutboxEventRepository;
import br.com.hospitalmanagement.agendamento.messaging.OutboxService;
import br.com.hospitalmanagement.agendamento.patient.api.dto.PatientRequest;
import br.com.hospitalmanagement.agendamento.patient.application.PatientService;
import br.com.hospitalmanagement.agendamento.professional.api.dto.ProfessionalRequest;
import br.com.hospitalmanagement.agendamento.professional.application.ProfessionalService;
import br.com.hospitalmanagement.agendamento.security.UserRole;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@ActiveProfiles("test")
class AppointmentOutboxTransactionIntegrationTests {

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

    @MockitoBean
    private OutboxService outboxService;

    @BeforeEach
    void clearDatabase() {
        appointmentRepository.deleteAll();
        outboxEventRepository.deleteAll();
    }

    @Test
    void rollsBackAppointmentWhenOutboxPersistenceFails() {
        var patient = patientService.create(new PatientRequest("Ana Silva", "ana@example.com", "11999990000"));
        var professional = professionalService.create(
                new ProfessionalRequest("Dr. Paulo Lima", "CRM-123", "Cardiology"));
        doThrow(new IllegalStateException("Outbox persistence failed"))
                .when(outboxService).enqueue(any(AppointmentEvent.class));
        OffsetDateTime startsAt = OffsetDateTime.now(ZoneOffset.UTC).plusDays(2);

        assertThatThrownBy(() -> appointmentService.create(new CreateAppointmentRequest(
                patient.id(), professional.id(), startsAt, startsAt.plusMinutes(30), "Consultation"),
                UserRole.MEDICO))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Outbox persistence failed");

        assertThat(appointmentRepository.count()).isZero();
        assertThat(outboxEventRepository.count()).isZero();
    }
}
