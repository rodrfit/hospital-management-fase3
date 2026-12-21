package br.com.hospitalmanagement.agendamento.appointment.application;

import br.com.hospitalmanagement.agendamento.appointment.api.dto.AppointmentResponse;
import br.com.hospitalmanagement.agendamento.appointment.api.dto.CreateAppointmentRequest;
import br.com.hospitalmanagement.agendamento.appointment.api.dto.UpdateAppointmentRequest;
import br.com.hospitalmanagement.agendamento.appointment.domain.Appointment;
import br.com.hospitalmanagement.agendamento.appointment.domain.AppointmentStatus;
import br.com.hospitalmanagement.agendamento.appointment.infrastructure.AppointmentRepository;
import br.com.hospitalmanagement.agendamento.messaging.AppointmentEvent;
import br.com.hospitalmanagement.agendamento.messaging.OutboxService;
import br.com.hospitalmanagement.agendamento.patient.domain.Patient;
import br.com.hospitalmanagement.agendamento.patient.infrastructure.PatientRepository;
import br.com.hospitalmanagement.agendamento.professional.domain.Professional;
import br.com.hospitalmanagement.agendamento.professional.infrastructure.ProfessionalRepository;
import br.com.hospitalmanagement.agendamento.shared.domain.ConflictException;
import br.com.hospitalmanagement.agendamento.shared.domain.ResourceNotFoundException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Coordinates appointment changes and records their events in the same database transaction.
 */
@Service
@Transactional
public class AppointmentService {

    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final ProfessionalRepository professionalRepository;
    private final OutboxService outboxService;

    public AppointmentService(
            AppointmentRepository appointmentRepository,
            PatientRepository patientRepository,
            ProfessionalRepository professionalRepository,
            OutboxService outboxService) {
        this.appointmentRepository = appointmentRepository;
        this.patientRepository = patientRepository;
        this.professionalRepository = professionalRepository;
        this.outboxService = outboxService;
    }

    public AppointmentResponse create(CreateAppointmentRequest request) {
        Patient patient = findPatient(request.patientId());
        Professional professional = findProfessional(request.professionalId());
        ensureNoConflicts(patient.getId(), professional.getId(), request.startsAt(), request.endsAt(), null);

        Appointment appointment = appointmentRepository.save(new Appointment(patient, professional,
                request.startsAt(), request.endsAt(), request.reason()));
        outboxService.enqueue(toEvent(appointment, "APPOINTMENT_CREATED"));
        return AppointmentResponse.from(appointment);
    }

    public AppointmentResponse update(UUID id, UpdateAppointmentRequest request) {
        Appointment appointment = findAppointment(id);
        Patient patient = findPatient(request.patientId());
        Professional professional = findProfessional(request.professionalId());
        if (request.status() == AppointmentStatus.SCHEDULED) {
            ensureNoConflicts(patient.getId(), professional.getId(), request.startsAt(), request.endsAt(), id);
        }

        appointment.update(patient, professional, request.startsAt(), request.endsAt(),
                request.reason(), request.status());
        appointmentRepository.save(appointment);
        outboxService.enqueue(toEvent(appointment, "APPOINTMENT_UPDATED"));
        return AppointmentResponse.from(appointment);
    }

    @Transactional(readOnly = true)
    public AppointmentResponse get(UUID id) {
        return AppointmentResponse.from(findAppointment(id));
    }

    @Transactional(readOnly = true)
    public List<AppointmentResponse> list() {
        return appointmentRepository.findAllByOrderByStartsAtAsc().stream()
                .map(AppointmentResponse::from)
                .toList();
    }

    private void ensureNoConflicts(UUID patientId, UUID professionalId,
                                   java.time.OffsetDateTime startsAt, java.time.OffsetDateTime endsAt, UUID excludedId) {
        if (appointmentRepository.hasProfessionalConflict(professionalId, AppointmentStatus.SCHEDULED,
                startsAt, endsAt, excludedId)) {
            throw new ConflictException("The professional already has an appointment in this time range");
        }
        if (appointmentRepository.hasPatientConflict(patientId, AppointmentStatus.SCHEDULED,
                startsAt, endsAt, excludedId)) {
            throw new ConflictException("The patient already has an appointment in this time range");
        }
    }

    private Appointment findAppointment(UUID id) {
        return appointmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", id));
    }

    private Patient findPatient(UUID id) {
        return patientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient", id));
    }

    private Professional findProfessional(UUID id) {
        return professionalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Professional", id));
    }

    private AppointmentEvent toEvent(Appointment appointment, String eventType) {
        return new AppointmentEvent(
                UUID.randomUUID(),
                eventType,
                Instant.now(),
                appointment.getId(),
                appointment.getPatient().getId(),
                appointment.getPatient().getFullName(),
                appointment.getPatient().getEmail(),
                appointment.getProfessional().getId(),
                appointment.getProfessional().getFullName(),
                appointment.getProfessional().getSpecialty(),
                appointment.getStartsAt(),
                appointment.getEndsAt(),
                appointment.getStatus().name());
    }
}
