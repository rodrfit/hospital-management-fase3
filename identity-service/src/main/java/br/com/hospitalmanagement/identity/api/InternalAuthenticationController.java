package br.com.hospitalmanagement.identity.api;

import br.com.hospitalmanagement.identity.api.dto.InternalAuthenticationRequest;
import br.com.hospitalmanagement.identity.api.dto.InternalAuthenticationResponse;
import br.com.hospitalmanagement.identity.application.CredentialValidationService;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InternalAuthenticationController {

    private final CredentialValidationService credentialValidationService;

    public InternalAuthenticationController(CredentialValidationService credentialValidationService) {
        this.credentialValidationService = credentialValidationService;
    }

    @PostMapping("/internal/v1/authenticate")
    public InternalAuthenticationResponse authenticate(
            @Valid @RequestBody InternalAuthenticationRequest request) {
        return credentialValidationService.authenticate(request.username(), request.password());
    }
}
