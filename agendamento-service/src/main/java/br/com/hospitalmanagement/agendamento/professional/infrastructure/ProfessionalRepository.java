package br.com.hospitalmanagement.agendamento.professional.infrastructure;

import br.com.hospitalmanagement.agendamento.professional.domain.Professional;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfessionalRepository extends JpaRepository<Professional, UUID> {

    List<Professional> findAllByOrderByFullNameAsc();
}
