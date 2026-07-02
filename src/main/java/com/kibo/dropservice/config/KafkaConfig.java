package com.kibo.dropservice.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    public static final String HOLD_EVENTS_TOPIC = "drop.hold.events";

    @Bean
    public NewTopic holdEventsTopic() {
        // Single partition is enough for this scope's ordering needs (events
        // for a given hold arrive in emission order). Bump partitions and key
        // by dropId if a consumer ever needs to scale out and per-drop
        // ordering still matters.
        return TopicBuilder.name(HOLD_EVENTS_TOPIC)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
