package com.instakill.interaction.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.instakill.interaction.domain.DomainEventPublisher;
import com.instakill.interaction.domain.LikeCreatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Publishes {@link LikeCreatedEvent}s to the RabbitMQ queue {@value #QUEUE}.
 * Failures are logged and never propagated, so a broker outage cannot break liking.
 */
@Component
@Primary
@ConditionalOnProperty(name = "instakill.events.rabbit.enabled", havingValue = "true", matchIfMissing = true)
public class RabbitMqDomainEventPublisher implements DomainEventPublisher {

    public static final String QUEUE = "like_events";

    private static final Logger log = LoggerFactory.getLogger(RabbitMqDomainEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public RabbitMqDomainEventPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publish(Object event) {
        if (!(event instanceof LikeCreatedEvent like)) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    send(like);
                }
            });
        } else {
            send(like);
        }
    }

    private void send(LikeCreatedEvent like) {
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("type", "LikeCreatedEvent");
            payload.put("postId", like.postId().toString());
            payload.put("userId", like.userId().toString());
            payload.put("occurredAt", like.occurredAt().toString());
            byte[] body = objectMapper.writeValueAsString(payload).getBytes(StandardCharsets.UTF_8);
            Message message = MessageBuilder.withBody(body)
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .build();
            rabbitTemplate.send("", QUEUE, message);
        } catch (Exception e) {
            log.warn("Could not publish LikeCreatedEvent to RabbitMQ: {}", e.toString());
        }
    }
}
