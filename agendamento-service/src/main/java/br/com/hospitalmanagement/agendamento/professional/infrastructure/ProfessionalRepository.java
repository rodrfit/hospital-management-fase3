package br.com.hospitalmanagement.agendamento.professional.infrastructure;

import br.com.hospitalmanagement.agendamento.professional.domain.Professional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProfessionalRepository extends JpaRepository<Professional, UUID> {

    List<Professional> findAllByOrderByFullNameAsc();

    Optional<Professional> findByRegistrationNumber(String registrationNumber);

    Optional<Professional> findByIdentityUserId(UUID identityUserId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Professional p where p.registrationNumber = :registrationNumber")
    Optional<Professional> findByRegistrationNumberForAssociation(
            @Param("registrationNumber") String registrationNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Professional p where p.id = :id")
    Optional<Professional> findByIdForAppointment(@Param("id") UUID id);
}
