package br.com.hospitalmanagement.agendamento.professional.application;

import br.com.hospitalmanagement.agendamento.professional.api.dto.ProfessionalRequest;
import br.com.hospitalmanagement.agendamento.professional.api.dto.ProfessionalResponse;
import br.com.hospitalmanagement.agendamento.professional.domain.Professional;
import br.com.hospitalmanagement.agendamento.professional.infrastructure.ProfessionalRepository;
import br.com.hospitalmanagement.agendamento.shared.domain.ResourceNotFoundException;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles professional registration and retrieval.
 */
@Service
@Transactional
public class ProfessionalService {

    private final ProfessionalRepository professionalRepository;

    public ProfessionalService(ProfessionalRepository professionalRepository) {
        this.professionalRepository = professionalRepository;
    }

    public ProfessionalResponse create(ProfessionalRequest request) {
        boolean active = request.active() == null || request.active();
        Professional professional = new Professional(request.fullName(), request.registrationNumber(),
                request.specialty(), active);
        return ProfessionalResponse.from(professionalRepository.save(professional));
    }

    public ProfessionalResponse update(UUID id, ProfessionalRequest request) {
        Professional professional = findProfessional(id);
        professional.update(request.fullName(), request.registrationNumber(), request.specialty());
        if (request.active() != null) {
            professional.setActive(request.active());
        }
        return ProfessionalResponse.from(professionalRepository.save(professional));
    }

    @Transactional(readOnly = true)
    public ProfessionalResponse get(UUID id) {
        return ProfessionalResponse.from(findProfessional(id));
    }

    @Transactional(readOnly = true)
    public List<ProfessionalResponse> list() {
        return professionalRepository.findAllByOrderByFullNameAsc().stream()
                .map(ProfessionalResponse::from)
                .toList();
    }

    public void delete(UUID id) {
        Professional professional = findProfessional(id);
        professionalRepository.delete(professional);
    }

    private Professional findProfessional(UUID id) {
        return professionalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Professional", id));
    }
}
