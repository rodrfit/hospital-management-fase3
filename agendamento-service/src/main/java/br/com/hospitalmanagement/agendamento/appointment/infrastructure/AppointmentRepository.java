package br.com.hospitalmanagement.agendamento.appointment.infrastructure;

import br.com.hospitalmanagement.agendamento.appointment.domain.Appointment;
import br.com.hospitalmanagement.agendamento.appointment.domain.AppointmentStatus;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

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
