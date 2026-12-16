package com.instakill.interaction.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.instakill.interaction.domain.LikeCreatedEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.io.IOException;
import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RabbitMqDomainEventPublisherTest {

    private final RabbitTemplate template = mock(RabbitTemplate.class);
    private final RabbitMqDomainEventPublisher publisher =
            new RabbitMqDomainEventPublisher(template, new ObjectMapper());

    @Test
    void publishesLikeEventAsJsonToQueue() throws IOException {
        UUID postId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        Instant now = Instant.parse("2026-01-01T10:00:00Z");

        publisher.publish(new LikeCreatedEvent(postId, userId, now));

        ArgumentCaptor<Message> captor = ArgumentCaptor.forClass(Message.class);
        verify(template).send(eq(""), eq("like_events"), captor.capture());
        JsonNode json = new ObjectMapper().readTree(new String(captor.getValue().getBody(), StandardCharsets.UTF_8));
        assertThat(json.get("type").asText()).isEqualTo("LikeCreatedEvent");
        assertThat(json.get("postId").asText()).isEqualTo(postId.toString());
        assertThat(json.get("userId").asText()).isEqualTo(userId.toString());
        assertThat(json.get("occurredAt").asText()).isEqualTo("2026-01-01T10:00:00Z");
    }

    @Test
    void ignoresOtherEvents() {
        publisher.publish("something else");
        verifyNoInteractions(template);
    }

    @Test
    void brokerFailureDoesNotPropagate() {
        doThrow(new AmqpConnectException(new ConnectException("down")))
                .when(template).send(anyString(), anyString(), any(Message.class));

        assertThatCode(() -> publisher.publish(new LikeCreatedEvent(UUID.randomUUID(), UUID.randomUUID(), Instant.now())))
                .doesNotThrowAnyException();
    }
}
