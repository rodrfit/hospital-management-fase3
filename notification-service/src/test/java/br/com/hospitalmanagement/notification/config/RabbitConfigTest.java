package br.com.hospitalmanagement.notification.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RabbitConfigTest {

    private final RabbitConfig config = new RabbitConfig();

    @Test
    void appointmentQueuesAreDurableAndBoundToTheProducerRoutingKeys() {
        TopicExchange exchange = config.appointmentEventsExchange();
        Queue createdQueue = config.appointmentCreatedQueue();
        Queue updatedQueue = config.appointmentUpdatedQueue();
        Binding createdBinding = config.appointmentCreatedBinding(createdQueue, exchange);
        Binding updatedBinding = config.appointmentUpdatedBinding(updatedQueue, exchange);

        assertEquals("scheduling.appointment.events", exchange.getName());
        assertTrue(exchange.isDurable());
        assertTrue(createdQueue.isDurable());
        assertTrue(updatedQueue.isDurable());
        assertEquals("appointments.created", createdBinding.getRoutingKey());
        assertEquals(createdQueue.getName(), createdBinding.getDestination());
        assertEquals("appointments.updated", updatedBinding.getRoutingKey());
        assertEquals(updatedQueue.getName(), updatedBinding.getDestination());
    }
}
