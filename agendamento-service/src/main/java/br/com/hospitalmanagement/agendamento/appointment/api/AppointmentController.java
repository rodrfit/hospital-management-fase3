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

import br.com.hospitalmanagement.agendamento.appointment.domain.AppointmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.time.OffsetDateTime;

@RestController
@RequestMapping("/api/v1/appointments")
public class AppointmentController {

    private final AppointmentService appointmentService;

    public AppointmentController(AppointmentService appointmentService) {
        this.appointmentService = appointmentService;
    }

    @PostMapping
    public ResponseEntity<AppointmentResponse> create(
            @Valid @RequestBody CreateAppointmentRequest request,
            @AuthenticationPrincipal AuthenticatedUser user) {
        AppointmentResponse response = appointmentService.create(request, user.role());
        return ResponseEntity.created(URI.create("/api/v1/appointments/" + response.id())).body(response);
    }

    @GetMapping
    public ResponseEntity<List<AppointmentResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) UUID patientId,
            @RequestParam(required = false) UUID professionalId,
            @RequestParam(required = false) AppointmentStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    OffsetDateTime startsAtFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
                    OffsetDateTime startsAtTo,
            @PageableDefault(size = 20, sort = {"startsAt", "id"}) Pageable pageable) {
        Page<AppointmentResponse> result = appointmentService.listForUser(
                user, patientId, professionalId, status, startsAtFrom, startsAtTo, pageable);
        return ResponseEntity.ok()
                .header("X-Total-Count", Long.toString(result.getTotalElements()))
                .header("X-Page", Integer.toString(result.getNumber()))
                .header("X-Size", Integer.toString(result.getSize()))
                .header("X-Total-Pages", Integer.toString(result.getTotalPages()))
                .body(result.getContent());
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
