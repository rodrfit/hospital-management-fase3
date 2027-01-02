package br.com.hospitalmanagement.agendamento.appointment.infrastructure;

import br.com.hospitalmanagement.agendamento.appointment.domain.Appointment;
import br.com.hospitalmanagement.agendamento.appointment.domain.AppointmentStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AppointmentRepository extends JpaRepository<Appointment, UUID> {

    List<Appointment> findAllByOrderByStartsAtAsc();

    @Query("""
            select a from Appointment a
            where a.patient.identityUserId = :identityUserId
            order by a.startsAt asc
            """)
    List<Appointment> findAllForPatientIdentity(
            @Param("identityUserId") UUID identityUserId);

    @Query("""
            select a from Appointment a
            where a.id = :appointmentId and a.patient.identityUserId = :identityUserId
            """)
    Optional<Appointment> findForPatientIdentity(
            @Param("appointmentId") UUID appointmentId,
            @Param("identityUserId") UUID identityUserId);

    @Query("""
            select a from Appointment a
            where (:identityUserId is null or a.patient.identityUserId = :identityUserId)
              and (:patientId is null or a.patient.id = :patientId)
              and (:professionalId is null or a.professional.id = :professionalId)
              and (:status is null or a.status = :status)
              and (:startsAtFrom is null or a.startsAt >= :startsAtFrom)
              and (:startsAtTo is null or a.startsAt < :startsAtTo)
            """)
    Page<Appointment> search(
            @Param("identityUserId") UUID identityUserId,
            @Param("patientId") UUID patientId,
            @Param("professionalId") UUID professionalId,
            @Param("status") AppointmentStatus status,
            @Param("startsAtFrom") OffsetDateTime startsAtFrom,
            @Param("startsAtTo") OffsetDateTime startsAtTo,
            Pageable pageable);

    @Query("""
            select a from Appointment a
            join fetch a.patient p
            join fetch a.professional pr
            where p.identityUserId = :identityUserId
              and a.status = :status
              and (:patientId is null or p.id = :patientId)
              and (:professionalId is null or pr.id = :professionalId)
              and (:startsAtFrom is null or a.startsAt >= :startsAtFrom)
              and (:startsAtTo is null or a.startsAt < :startsAtTo)
            order by a.startsAt asc, a.id asc
            """)
    List<Appointment> findClinicalAppointmentsForPatient(
            @Param("identityUserId") UUID identityUserId,
            @Param("patientId") UUID patientId,
            @Param("professionalId") UUID professionalId,
            @Param("status") AppointmentStatus status,
            @Param("startsAtFrom") OffsetDateTime startsAtFrom,
            @Param("startsAtTo") OffsetDateTime startsAtTo);

    @Query("""
            select a from Appointment a
            join fetch a.patient p
            join fetch a.professional pr
            where pr.identityUserId = :identityUserId
              and a.status = :status
              and (:patientId is null or p.id = :patientId)
              and (:professionalId is null or pr.id = :professionalId)
              and (:startsAtFrom is null or a.startsAt >= :startsAtFrom)
              and (:startsAtTo is null or a.startsAt < :startsAtTo)
            order by a.startsAt asc, a.id asc
            """)
    List<Appointment> findClinicalAppointmentsForProfessional(
            @Param("identityUserId") UUID identityUserId,
            @Param("patientId") UUID patientId,
            @Param("professionalId") UUID professionalId,
            @Param("status") AppointmentStatus status,
            @Param("startsAtFrom") OffsetDateTime startsAtFrom,
            @Param("startsAtTo") OffsetDateTime startsAtTo);

    @Query("""
            select case when count(a) > 0 then true else false end
            from Appointment a
            where a.professional.id = :professionalId and a.status = :status
            	and a.startsAt < :requestedEnd and a.endsAt > :requestedStart
            	and (:excludedId is null or a.id <> :excludedId)
            """)
    boolean hasProfessionalConflict(
            @Param("professionalId") UUID professionalId,
            @Param("status") AppointmentStatus status,
            @Param("requestedStart") OffsetDateTime requestedStart,
            @Param("requestedEnd") OffsetDateTime requestedEnd,
            @Param("excludedId") UUID excludedId);

    @Query("""
            select case when count(a) > 0 then true else false end
            from Appointment a
            where a.patient.id = :patientId and a.status = :status
            	and a.startsAt < :requestedEnd and a.endsAt > :requestedStart
            	and (:excludedId is null or a.id <> :excludedId)
            """)
    boolean hasPatientConflict(
            @Param("patientId") UUID patientId,
            @Param("status") AppointmentStatus status,
            @Param("requestedStart") OffsetDateTime requestedStart,
            @Param("requestedEnd") OffsetDateTime requestedEnd,
            @Param("excludedId") UUID excludedId);
}
