package br.com.hospitalmanagement.agendamento.appointment.application;

import br.com.hospitalmanagement.agendamento.appointment.api.graphql.ConsultationView;
import br.com.hospitalmanagement.agendamento.appointment.domain.Appointment;
import br.com.hospitalmanagement.agendamento.appointment.domain.AppointmentStatus;
import br.com.hospitalmanagement.agendamento.appointment.infrastructure.AppointmentRepository;
import br.com.hospitalmanagement.agendamento.security.AuthenticatedUser;
import br.com.hospitalmanagement.agendamento.security.UserRole;
import br.com.hospitalmanagement.agendamento.shared.domain.ConflictException;
import br.com.hospitalmanagement.agendamento.shared.domain.ResourceNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class ConsultationGraphqlService {

    private static final int MAX_NOTE_LENGTH = 10_000;

    private final AppointmentRepository appointmentRepository;

    public ConsultationGraphqlService(AppointmentRepository appointmentRepository) {
        this.appointmentRepository = appointmentRepository;
    }

    @Transactional(readOnly = true)
    public List<ConsultationView> history(
            AuthenticatedUser user,
            String patientId,
            String professionalId,
            String from,
            String to) {
        return findAppointments(user, patientId, professionalId, from, to, AppointmentStatus.COMPLETED, false);
    }

    @Transactional(readOnly = true)
    public List<ConsultationView> upcoming(
            AuthenticatedUser user,
            String patientId,
            String professionalId,
            String from,
            String to) {
        return findAppointments(user, patientId, professionalId, from, to, AppointmentStatus.SCHEDULED, true);
    }

    public ConsultationView recordClinicalNote(
            AuthenticatedUser user, String appointmentId, String note) {
        requireRole(user, UserRole.MEDICO);
        UUID id = parseId(appointmentId, "appointmentId");
        if (note == null || note.isBlank() || note.length() > MAX_NOTE_LENGTH) {
            throw new InvalidAppointmentRequestException(
                    "Clinical note must contain 1 to 10000 characters");
        }

        Appointment appointment = appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Consultation", id));
        if (!user.id().equals(appointment.getProfessional().getIdentityUserId())) {
            throw new ResourceNotFoundException("Consultation", id);
        }
        if (appointment.getStatus() != AppointmentStatus.COMPLETED) {
            throw new ConflictException("Clinical notes can only be recorded for completed consultations");
        }

        appointment.recordClinicalNote(note.trim());
        appointmentRepository.saveAndFlush(appointment);
        return ConsultationView.from(appointment);
    }

    private List<ConsultationView> findAppointments(
            AuthenticatedUser user,
            String patientIdValue,
            String professionalIdValue,
            String fromValue,
            String toValue,
            AppointmentStatus status,
            boolean futureOnly) {
        requireReadRole(user);
        UUID patientId = parseOptionalId(patientIdValue, "patientId");
        UUID professionalId = parseOptionalId(professionalIdValue, "professionalId");
        OffsetDateTime from = parseOptionalDateTime(fromValue, "from");
        OffsetDateTime to = parseOptionalDateTime(toValue, "to");
        if (from != null && to != null && !to.isAfter(from)) {
            throw new InvalidAppointmentRequestException("to must be later than from");
        }

        if (futureOnly) {
            OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
            from = from == null || from.isBefore(now) ? now : from;
            if (to != null && !to.isAfter(now)) {
                return List.of();
            }
        }

        List<Appointment> appointments;
        if (user.role() == UserRole.PACIENTE) {
            appointments = appointmentRepository.findClinicalAppointmentsForPatient(
                    user.id(), patientId, professionalId, status, from, to);
        } else {
            appointments = appointmentRepository.findClinicalAppointmentsForProfessional(
                    user.id(), patientId, professionalId, status, from, to);
        }
        return appointments.stream().map(ConsultationView::from).toList();
    }

    private void requireReadRole(AuthenticatedUser user) {
        if (user == null || user.id() == null
                || (user.role() != UserRole.MEDICO && user.role() != UserRole.PACIENTE)) {
            throw new AccessDeniedException("Only a linked patient or physician can access consultations");
        }
    }

    private void requireRole(AuthenticatedUser user, UserRole role) {
        if (user == null || user.id() == null || user.role() != role) {
            throw new AccessDeniedException("Only the linked physician can record clinical notes");
        }
    }

    private UUID parseOptionalId(String value, String field) {
        return value == null ? null : parseId(value, field);
    }

    private UUID parseId(String value, String field) {
        if (value == null) {
            throw new InvalidAppointmentRequestException(field + " is required");
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException exception) {
            throw new InvalidAppointmentRequestException(field + " must be a UUID");
        }
    }

    private OffsetDateTime parseOptionalDateTime(String value, String field) {
        if (value == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value);
        } catch (RuntimeException exception) {
            throw new InvalidAppointmentRequestException(field + " must be an ISO-8601 offset date-time");
        }
    }
}
