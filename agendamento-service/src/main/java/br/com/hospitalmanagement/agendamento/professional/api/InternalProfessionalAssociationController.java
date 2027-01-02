package br.com.hospitalmanagement.agendamento.professional.api;

import br.com.hospitalmanagement.agendamento.professional.api.dto.ProfessionalAssociationRequest;
import br.com.hospitalmanagement.agendamento.professional.application.ProfessionalAssociationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/professional-associations")
public class InternalProfessionalAssociationController {

    private final ProfessionalAssociationService professionalAssociationService;

    public InternalProfessionalAssociationController(
            ProfessionalAssociationService professionalAssociationService) {
        this.professionalAssociationService = professionalAssociationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void associate(@Valid @RequestBody ProfessionalAssociationRequest request) {
        professionalAssociationService.associate(request.registrationNumber(), request.identityUserId());
    }
}
