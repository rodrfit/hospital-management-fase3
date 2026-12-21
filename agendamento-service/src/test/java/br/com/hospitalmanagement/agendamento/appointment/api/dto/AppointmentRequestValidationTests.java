package br.com.hospitalmanagement.agendamento.appointment.api.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;

import java.time.OffsetDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class AppointmentRequestValidationTests {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void rejectsEndTimeThatIsNotAfterStartTime() {
        CreateAppointmentRequest request = new CreateAppointmentRequest(
                UUID.randomUUID(), UUID.randomUUID(),
                OffsetDateTime.parse("2027-01-10T10:00:00-03:00"),
                OffsetDateTime.parse("2027-01-10T09:00:00-03:00"), null);

        assertThat(validator.validate(request))
                .anyMatch(violation -> violation.getMessage().equals("endsAt must be later than startsAt"));
    }

    @Test
    void acceptsValidTimeRange() {
        CreateAppointmentRequest request = new CreateAppointmentRequest(
                UUID.randomUUID(), UUID.randomUUID(),
                OffsetDateTime.parse("2027-01-10T09:00:00-03:00"),
                OffsetDateTime.parse("2027-01-10T10:00:00-03:00"), null);

        assertThat(validator.validate(request)).isEmpty();
    }
}
