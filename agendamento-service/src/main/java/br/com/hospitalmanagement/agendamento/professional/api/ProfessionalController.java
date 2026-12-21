package br.com.hospitalmanagement.agendamento.professional.api;

import br.com.hospitalmanagement.agendamento.professional.api.dto.ProfessionalRequest;
import br.com.hospitalmanagement.agendamento.professional.api.dto.ProfessionalResponse;
import br.com.hospitalmanagement.agendamento.professional.application.ProfessionalService;
import jakarta.validation.Valid;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/professionals")
public class ProfessionalController {

    private final ProfessionalService professionalService;

    public ProfessionalController(ProfessionalService professionalService) {
        this.professionalService = professionalService;
    }

    @PostMapping
    public ResponseEntity<ProfessionalResponse> create(@Valid @RequestBody ProfessionalRequest request) {
        ProfessionalResponse response = professionalService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/professionals/" + response.id())).body(response);
    }

    @GetMapping
    public List<ProfessionalResponse> list() {
        return professionalService.list();
    }

    @GetMapping("/{id}")
    public ProfessionalResponse get(@PathVariable UUID id) {
        return professionalService.get(id);
    }

    @PutMapping("/{id}")
    public ProfessionalResponse update(@PathVariable UUID id, @Valid @RequestBody ProfessionalRequest request) {
        return professionalService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        professionalService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
