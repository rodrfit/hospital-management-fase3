package br.com.hospitalmanagement.agendamento.appointment.api.graphql;

import br.com.hospitalmanagement.agendamento.appointment.application.ConsultationGraphqlService;
import br.com.hospitalmanagement.agendamento.security.AuthenticatedUser;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;

import java.util.List;

@Controller
public class ConsultationGraphqlController {

    private final ConsultationGraphqlService consultationService;

    public ConsultationGraphqlController(ConsultationGraphqlService consultationService) {
        this.consultationService = consultationService;
    }

    @QueryMapping
    public List<ConsultationView> consultationHistory(
            @Argument String patientId,
            @Argument String professionalId,
            @Argument String from,
            @Argument String to) {
        return consultationService.history(currentUser(), patientId, professionalId, from, to);
    }

    @QueryMapping
    public List<ConsultationView> upcomingAppointments(
            @Argument String patientId,
            @Argument String professionalId,
            @Argument String from,
            @Argument String to) {
        return consultationService.upcoming(currentUser(), patientId, professionalId, from, to);
    }

    @MutationMapping
    public ConsultationView recordClinicalNote(
            @Argument String appointmentId, @Argument String note) {
        return consultationService.recordClinicalNote(currentUser(), appointmentId, note);
    }

    private AuthenticatedUser currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser user)) {
            throw new AccessDeniedException("An authenticated user is required");
        }
        return user;
    }
}
