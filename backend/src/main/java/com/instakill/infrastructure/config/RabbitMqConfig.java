package com.instakill.infrastructure.config;

import com.instakill.interaction.infrastructure.RabbitMqDomainEventPublisher;
import org.springframework.amqp.core.Queue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMqConfig {

    @Bean
    public Queue likeEventsQueue() {
        return new Queue(RabbitMqDomainEventPublisher.QUEUE, true);
    }
}
