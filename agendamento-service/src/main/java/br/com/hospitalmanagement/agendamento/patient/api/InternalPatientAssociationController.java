package br.com.hospitalmanagement.agendamento.patient.api;

import br.com.hospitalmanagement.agendamento.patient.api.dto.PatientAssociationRequest;
import br.com.hospitalmanagement.agendamento.patient.application.PatientAssociationService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1/patient-associations")
public class InternalPatientAssociationController {

    private final PatientAssociationService patientAssociationService;

    public InternalPatientAssociationController(PatientAssociationService patientAssociationService) {
        this.patientAssociationService = patientAssociationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void associate(@Valid @RequestBody PatientAssociationRequest request) {
        patientAssociationService.associate(request.email(), request.identityUserId());
    }
}
