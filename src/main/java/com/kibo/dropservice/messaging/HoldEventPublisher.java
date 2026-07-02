package com.kibo.dropservice.messaging;

import com.kibo.dropservice.config.KafkaConfig;
import com.kibo.dropservice.entity.Hold;
import com.kibo.dropservice.messaging.events.HoldEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;

@Component
public class HoldEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(HoldEventPublisher.class);

    private final KafkaTemplate<String, HoldEvent> kafkaTemplate;

    public HoldEventPublisher(KafkaTemplate<String, HoldEvent> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    public void publish(String eventType, Hold hold) {
        HoldEvent event = new HoldEvent(
                eventType, hold.getId(), hold.getDropId(),
                hold.getCustomerId(), hold.getQuantity(), Instant.now()
        );
        // Key by dropId so all events for the same drop land in the same
        // partition and stay in emission order for any per-drop consumer.
        String key = String.valueOf(hold.getDropId());
        try {
            kafkaTemplate.send(KafkaConfig.HOLD_EVENTS_TOPIC, key, event);
        } catch (Exception e) {
            // Deliberate choice: a broker outage should not fail the customer-facing
            // transaction. The hold state in MySQL is the source of truth; the event
            // is a best-effort side effect for downstream consumers. Logged for
            // visibility / alerting rather than propagated.
            log.error("Failed to publish {} event for hold {}: {}", eventType, hold.getId(), e.getMessage());
        }
    }
}
