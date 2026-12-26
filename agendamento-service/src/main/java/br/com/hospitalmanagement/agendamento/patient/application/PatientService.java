package br.com.hospitalmanagement.agendamento.patient.application;

import br.com.hospitalmanagement.agendamento.patient.api.dto.PatientRequest;
import br.com.hospitalmanagement.agendamento.patient.api.dto.PatientResponse;
import br.com.hospitalmanagement.agendamento.patient.domain.Patient;
import br.com.hospitalmanagement.agendamento.patient.infrastructure.PatientRepository;
import br.com.hospitalmanagement.agendamento.shared.domain.ResourceNotFoundException;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles patient registration and retrieval without exposing persistence entities through the API.
 */
@Service
@Transactional
public class PatientService {

    private final PatientRepository patientRepository;

    public PatientService(PatientRepository patientRepository) {
        this.patientRepository = patientRepository;
    }

    public PatientResponse create(PatientRequest request) {
        boolean active = request.active() == null || request.active();
        Patient patient = new Patient(request.fullName(), request.email(), request.phone(), active);
        return PatientResponse.from(patientRepository.save(patient));
    }

    public PatientResponse update(UUID id, PatientRequest request) {
        Patient patient = findPatient(id);
        patient.update(request.fullName(), request.email(), request.phone());
        if (request.active() != null) {
            patient.setActive(request.active());
        }
        return PatientResponse.from(patientRepository.save(patient));
    }

    @Transactional(readOnly = true)
    public PatientResponse get(UUID id) {
        return PatientResponse.from(findPatient(id));
    }

    @Transactional(readOnly = true)
    public List<PatientResponse> list() {
        return patientRepository.findAllByOrderByFullNameAsc().stream()
                .map(PatientResponse::from)
                .toList();
    }

    public void delete(UUID id) {
        Patient patient = findPatient(id);
        patientRepository.delete(patient);
    }

    private Patient findPatient(UUID id) {
        return patientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Patient", id));
    }
}
