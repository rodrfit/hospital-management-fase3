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
import br.com.hospitalmanagement.agendamento.security.AuthenticatedUser;
import br.com.hospitalmanagement.agendamento.security.UserRole;
import br.com.hospitalmanagement.agendamento.shared.domain.ConflictException;
import br.com.hospitalmanagement.agendamento.shared.domain.ResourceNotFoundException;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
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
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of("id", "startsAt", "endsAt", "status");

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

    public AppointmentResponse create(CreateAppointmentRequest request, UserRole role) {
        requireSchedulingRole(role);
        validateSchedulingTime(request.startsAt(), request.endsAt());
        Patient patient = findActivePatientForUpdate(request.patientId());
        Professional professional = findActiveProfessionalForUpdate(request.professionalId());
        ensureNoConflicts(patient.getId(), professional.getId(), request.startsAt(), request.endsAt(), null);

        Appointment appointment = appointmentRepository.saveAndFlush(new Appointment(patient, professional,
                request.startsAt(), request.endsAt(), request.reason()));
        outboxService.enqueue(toEvent(appointment, "APPOINTMENT_CREATED"));
        return AppointmentResponse.from(appointment);
    }

    public AppointmentResponse update(UUID id, UpdateAppointmentRequest request, UserRole role) {
        requireSchedulingRole(role);
        if (request.version() == null) {
            throw new InvalidAppointmentRequestException(
                    "Appointment version is required");
        }

        Appointment appointment = findAppointment(id);
        if (appointment.getStatus() != AppointmentStatus.SCHEDULED) {
            throw new ConflictException("A completed or cancelled appointment cannot be changed");
        }

        if (request.version() != appointment.getVersion()) {
            throw new ConflictException(
                    "The appointment was changed by another request");
        }

        Patient patient;
        Professional professional;
        if (request.status() == AppointmentStatus.SCHEDULED) {
            validateSchedulingTime(request.startsAt(), request.endsAt());
            patient = findActivePatientForUpdate(request.patientId());
            professional = findActiveProfessionalForUpdate(request.professionalId());
            ensureNoConflicts(patient.getId(), professional.getId(), request.startsAt(), request.endsAt(), id);
        } else {
            ensureTerminalTransitionDoesNotReschedule(appointment, request);
            patient = appointment.getPatient();
            professional = appointment.getProfessional();
        }

        String reason = request.reason();
        if (role == UserRole.ENFERMEIRO) {
            if (reason != null && !Objects.equals(reason, appointment.getReason())) {
                throw new AccessDeniedException("Not allowed to modify the appointment reason");
            }
            reason = appointment.getReason();
        }

        appointment.update(patient, professional, request.startsAt(), request.endsAt(), reason, request.status());
        appointmentRepository.saveAndFlush(appointment);
        String eventType = request.status() == AppointmentStatus.CANCELLED
                ? "APPOINTMENT_CANCELLED"
                : "APPOINTMENT_UPDATED";
        outboxService.enqueue(toEvent(appointment, eventType));
        return AppointmentResponse.from(appointment);
    }

    @Transactional(readOnly = true)
    public AppointmentResponse get(UUID id) {
        return AppointmentResponse.from(findAppointment(id));
    }

    @Transactional(readOnly = true)
    public Page<AppointmentResponse> listForUser(
            AuthenticatedUser user,
            UUID patientId,
            UUID professionalId,
            AppointmentStatus status,
            OffsetDateTime startsAtFrom,
            OffsetDateTime startsAtTo,
            Pageable pageable) {
        requireReadRole(user);
        if (startsAtFrom != null && startsAtTo != null && !startsAtTo.isAfter(startsAtFrom)) {
            throw new InvalidAppointmentRequestException("startsAtTo must be later than startsAtFrom");
        }
        Pageable boundedPageable = validatePageable(pageable);
        UUID identityUserId = user.role() == UserRole.PACIENTE ? user.id() : null;
        return appointmentRepository.search(identityUserId, patientId, professionalId, status,
                        startsAtFrom, startsAtTo, boundedPageable)
                .map(AppointmentResponse::from);
    }

    @Transactional(readOnly = true)
    public AppointmentResponse getForUser(UUID appointmentId, AuthenticatedUser user) {
        requireReadRole(user);
        if (user.role() != UserRole.PACIENTE) {
            return get(appointmentId);
        }
        Appointment appointment = appointmentRepository.findForPatientIdentity(appointmentId, user.id())
                .orElseThrow(() -> new ResourceNotFoundException("Appointment", appointmentId));
        return AppointmentResponse.from(appointment);
    }

    private void requireSchedulingRole(UserRole role) {
        if (role != UserRole.MEDICO && role != UserRole.ENFERMEIRO) {
            throw new AccessDeniedException("Only MEDICO and ENFERMEIRO can manage appointments");
        }
    }

    private void requireReadRole(AuthenticatedUser user) {
        if (user == null || user.role() == null) {
            throw new AccessDeniedException("An authenticated user is required");
        }
        if (user.role() != UserRole.MEDICO
                && user.role() != UserRole.ENFERMEIRO
                && user.role() != UserRole.PACIENTE) {
            throw new AccessDeniedException("This role cannot access clinical appointments");
        }
        if (user.role() == UserRole.PACIENTE && user.id() == null) {
            throw new AccessDeniedException("The patient identity is missing");
        }
    }

    private Pageable validatePageable(Pageable pageable) {
        if (pageable == null || pageable.getPageSize() < 1 || pageable.getPageSize() > 100) {
            throw new InvalidAppointmentRequestException("Page size must be between 1 and 100");
        }
        Sort sort = pageable.getSort();
        for (Sort.Order order : sort) {
            if (!ALLOWED_SORT_FIELDS.contains(order.getProperty())) {
                throw new InvalidAppointmentRequestException("Unsupported appointment sort field");
            }
        }
        if (sort.isUnsorted()) {
            sort = Sort.by(Sort.Order.asc("startsAt"));
        }
        if (sort.stream().noneMatch(order -> order.getProperty().equals("id"))) {
            sort = sort.and(Sort.by(Sort.Order.asc("id")));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }

    private void validateSchedulingTime(OffsetDateTime startsAt, OffsetDateTime endsAt) {
        if (startsAt == null || endsAt == null || !endsAt.isAfter(startsAt)) {
            throw new InvalidAppointmentRequestException("endsAt must be later than startsAt");
        }
        if (!startsAt.isAfter(OffsetDateTime.now(ZoneOffset.UTC))) {
            throw new InvalidAppointmentRequestException("Appointments must start in the future");
        }
        Duration duration = Duration.between(startsAt, endsAt);
        if (duration.compareTo(Duration.ofMinutes(15)) < 0
                || duration.compareTo(Duration.ofMinutes(240)) > 0) {
            throw new InvalidAppointmentRequestException(
                    "Appointment duration must be between 15 and 240 minutes");
        }
    }

    private void ensureTerminalTransitionDoesNotReschedule(
            Appointment appointment, UpdateAppointmentRequest request) {
        if (request.status() != AppointmentStatus.CANCELLED
                && request.status() != AppointmentStatus.COMPLETED) {
            throw new ConflictException("Unsupported appointment status transition");
        }
        if (!Objects.equals(appointment.getPatient().getId(), request.patientId())
                || !Objects.equals(appointment.getProfessional().getId(), request.professionalId())
                || !sameInstant(appointment.getStartsAt(), request.startsAt())
                || !sameInstant(appointment.getEndsAt(), request.endsAt())) {
            throw new ConflictException("A terminal status change cannot reschedule an appointment");
        }
    }

    private boolean sameInstant(OffsetDateTime first, OffsetDateTime second) {
        return first != null && second != null && first.isEqual(second);
    }

    private void ensureNoConflicts(UUID patientId, UUID professionalId,
                                   OffsetDateTime startsAt, OffsetDateTime endsAt, UUID excludedId) {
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

    private Patient findActivePatientForUpdate(UUID id) {
        Patient patient = patientRepository.findByIdForAppointment(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient", id));
        if (!patient.isActive()) {
            throw new ConflictException("The patient is inactive");
        }
        return patient;
    }

    private Professional findActiveProfessionalForUpdate(UUID id) {
        Professional professional = professionalRepository.findByIdForAppointment(id)
                .orElseThrow(() -> new ResourceNotFoundException("Professional", id));
        if (!professional.isActive()) {
            throw new ConflictException("The professional is inactive");
        }
        return professional;
    }

    private AppointmentEvent toEvent(Appointment appointment, String eventType) {
        return new AppointmentEvent(
                UUID.randomUUID(),
                eventType,
                Instant.now(),
                appointment.getId(),
                appointment.getPatient().getId(),
                appointment.getProfessional().getId(),
                appointment.getStartsAt(),
                appointment.getEndsAt(),
                appointment.getStatus().name());
    }
}
