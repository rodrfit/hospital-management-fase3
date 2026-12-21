package br.com.hospitalmanagement.notification.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String APPOINTMENT_EVENTS_EXCHANGE = "scheduling.appointment.events";

    @Bean
    TopicExchange appointmentEventsExchange() {
        return new TopicExchange(APPOINTMENT_EVENTS_EXCHANGE, true, false);
    }

    @Bean
    Queue appointmentCreatedQueue() {
        return new Queue("notifications.appointment.created", true);
    }

    @Bean
    Binding appointmentCreatedBinding(Queue appointmentCreatedQueue, TopicExchange appointmentEventsExchange) {
        return BindingBuilder.bind(appointmentCreatedQueue)
                .to(appointmentEventsExchange)
                .with("appointments.created");
    }

    @Bean
    Queue appointmentUpdatedQueue() {
        return new Queue("notifications.appointment.updated", true);
    }

    @Bean
    Binding appointmentUpdatedBinding(Queue appointmentUpdatedQueue, TopicExchange appointmentEventsExchange) {
        return BindingBuilder.bind(appointmentUpdatedQueue)
                .to(appointmentEventsExchange)
                .with("appointments.updated");
    }
}
