package br.com.hospitalmanagement.agendamento.patient.infrastructure;

import br.com.hospitalmanagement.agendamento.patient.domain.Patient;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PatientRepository extends JpaRepository<Patient, UUID> {

    List<Patient> findAllByOrderByFullNameAsc();

    List<Patient> findAllByEmailIgnoreCase(String email);

    Optional<Patient> findByIdentityUserId(UUID identityUserId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Patient p where p.id = :id")
    Optional<Patient> findByIdForAppointment(@Param("id") UUID id);
}
