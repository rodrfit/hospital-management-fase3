package br.com.hospitalmanagement.agendamento.appointment.api;

import br.com.hospitalmanagement.agendamento.appointment.api.dto.AppointmentResponse;
import br.com.hospitalmanagement.agendamento.appointment.api.dto.CreateAppointmentRequest;
import br.com.hospitalmanagement.agendamento.appointment.api.dto.UpdateAppointmentRequest;
import br.com.hospitalmanagement.agendamento.appointment.application.AppointmentService;
import br.com.hospitalmanagement.agendamento.security.AuthenticatedUser;
import jakarta.validation.Valid;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping
    public ResponseEntity<AppointmentResponse> create(@Valid @RequestBody CreateAppointmentRequest request) {
        AppointmentResponse response = appointmentService.create(request);
        return ResponseEntity.created(URI.create("/api/v1/appointments/" + response.id())).body(response);
    }

    @GetMapping
    public List<AppointmentResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return appointmentService.listForUser(user);
    }

    @GetMapping("/{id}")
    public AppointmentResponse get(
            @PathVariable UUID id,
            @AuthenticationPrincipal AuthenticatedUser user) {
        return appointmentService.getForUser(id, user);
    }

    @PutMapping("/{id}")
    public AppointmentResponse update(@PathVariable UUID id,
                                      @Valid @RequestBody UpdateAppointmentRequest request,
                                      @AuthenticationPrincipal AuthenticatedUser user) {
        return appointmentService.update(id, request, user.role());
    }
}
