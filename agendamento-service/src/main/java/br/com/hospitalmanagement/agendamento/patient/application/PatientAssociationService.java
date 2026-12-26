package br.com.hospitalmanagement.agendamento.patient.application;

import br.com.hospitalmanagement.agendamento.patient.domain.Patient;
import br.com.hospitalmanagement.agendamento.patient.infrastructure.PatientRepository;
import br.com.hospitalmanagement.agendamento.shared.domain.ConflictException;
import br.com.hospitalmanagement.agendamento.shared.domain.ResourceNotFoundException;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class PatientAssociationService {

    private final PatientRepository patientRepository;

    public PatientAssociationService(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    public void associate(String email, UUID identityUserId) {
        var matches = patientRepository.findAllByEmailIgnoreCase(email.trim());
        if (matches.isEmpty()) {
            throw new ResourceNotFoundException("Patient", email);
        }
        if (matches.size() != 1) {
            throw new ConflictException("The patient email does not identify a unique record");
        }

        Patient patient = matches.getFirst();
        UUID linkedUserId = patient.getIdentityUserId();
        if (linkedUserId != null && !linkedUserId.equals(identityUserId)) {
            throw new ConflictException("The patient record is already associated");
        }

        var existingPatient = patientRepository.findByIdentityUserId(identityUserId);
        if (existingPatient.isPresent() && !existingPatient.get().getId().equals(patient.getId())) {
            throw new ConflictException("The identity user is already associated with another patient");
        }

        if (linkedUserId == null) {
            patient.associateIdentityUser(identityUserId);
            try {
                patientRepository.saveAndFlush(patient);
            } catch (DataIntegrityViolationException exception) {
                throw new ConflictException("The patient or identity user is already associated");
            }
        }
    }
}
