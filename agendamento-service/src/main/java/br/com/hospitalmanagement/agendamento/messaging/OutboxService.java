package br.com.hospitalmanagement.agendamento.messaging;

import br.com.hospitalmanagement.agendamento.config.RabbitConfig;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    public OutboxService(OutboxEventRepository outboxEventRepository, ObjectMapper objectMapper) {
        this.outboxEventRepository = outboxEventRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void enqueue(AppointmentEvent event) {
        String routingKey = switch (event.eventType()) {
            case "APPOINTMENT_CREATED" -> "appointments.created";
            case "APPOINTMENT_UPDATED" -> "appointments.updated";
            case "APPOINTMENT_CANCELLED" -> "appointments.cancelled";
            default -> throw new IllegalArgumentException("Unsupported appointment event type: " + event.eventType());
        };

        try {
            String payload = objectMapper.writeValueAsString(event);
            outboxEventRepository.save(new OutboxEvent(RabbitConfig.APPOINTMENT_EVENTS_EXCHANGE,
                    routingKey, payload, event.occurredAt()));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize appointment event", exception);
        }
    }
}
