package br.com.hospitalmanagement.agendamento.professional.application;

import br.com.hospitalmanagement.agendamento.professional.domain.Professional;
import br.com.hospitalmanagement.agendamento.professional.infrastructure.ProfessionalRepository;
import br.com.hospitalmanagement.agendamento.shared.domain.ConflictException;
import br.com.hospitalmanagement.agendamento.shared.domain.ResourceNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class ProfessionalAssociationService {

    private final ProfessionalRepository professionalRepository;

    public ProfessionalAssociationService(ProfessionalRepository professionalRepository) {
        this.professionalRepository = professionalRepository;
    }

    public void associate(String registrationNumber, UUID identityUserId) {
        Professional professional = professionalRepository
                .findByRegistrationNumberForAssociation(registrationNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Professional", registrationNumber));

        UUID linkedUserId = professional.getIdentityUserId();
        if (linkedUserId != null && !linkedUserId.equals(identityUserId)) {
            throw new ConflictException("The professional record is already associated");
        }

        var existingProfessional = professionalRepository.findByIdentityUserId(identityUserId);
        if (existingProfessional.isPresent()
                && !existingProfessional.get().getId().equals(professional.getId())) {
            throw new ConflictException("The identity user is already associated with another professional");
        }

        if (linkedUserId == null) {
            professional.associateIdentityUser(identityUserId);
            try {
                professionalRepository.saveAndFlush(professional);
            } catch (DataIntegrityViolationException exception) {
                throw new ConflictException("The professional or identity user is already associated");
            }
        }
    }
}
