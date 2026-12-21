package br.com.hospitalmanagement.agendamento.patient.infrastructure;

import br.com.hospitalmanagement.agendamento.patient.domain.Patient;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PatientRepository extends JpaRepository<Patient, UUID> {

    List<Patient> findAllByOrderByFullNameAsc();
}
