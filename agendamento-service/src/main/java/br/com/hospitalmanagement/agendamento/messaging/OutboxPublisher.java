package br.com.hospitalmanagement.agendamento.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@ConditionalOnProperty(name = "app.outbox.publisher.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxPublisher {

    private static final Logger LOGGER = LoggerFactory.getLogger(OutboxPublisher.class);
    private static final long CONFIRM_TIMEOUT_SECONDS = 5;

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;

    public OutboxPublisher(OutboxEventRepository outboxEventRepository, RabbitTemplate rabbitTemplate) {
        this.outboxEventRepository = outboxEventRepository;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${app.outbox.publisher.fixed-delay:1000}")
    public void publishPending() {
        for (OutboxEvent event : outboxEventRepository.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc()) {
            try {
                publish(event);
                event.markPublished(java.time.Instant.now());
                outboxEventRepository.save(event);
            } catch (AmqpException | ExecutionException | TimeoutException exception) {
                event.recordFailure(exception.getMessage());
                outboxEventRepository.save(event);
                LOGGER.warn("Could not publish outbox event {}: {}", event.getId(), exception.getMessage());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                event.recordFailure(exception.getMessage());
                outboxEventRepository.save(event);
                LOGGER.warn("Interrupted while publishing outbox event {}", event.getId());
                return;
            }
        }
    }

    private void publish(OutboxEvent event) throws InterruptedException, ExecutionException, TimeoutException {
        CorrelationData correlation = new CorrelationData(event.getId().toString());
        rabbitTemplate.convertAndSend(event.getExchangeName(), event.getRoutingKey(), event.getPayload(), message -> {
            message.getMessageProperties().setContentType(MessageProperties.CONTENT_TYPE_JSON);
            return message;
        }, correlation);

        CorrelationData.Confirm confirmation = correlation.getFuture()
                .get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        if (!confirmation.ack()) {
            throw new AmqpException("RabbitMQ rejected the message: " + confirmation.reason());
        }
        if (correlation.getReturned() != null) {
            throw new AmqpException("RabbitMQ could not route the message to a queue");
        }
    }
}
