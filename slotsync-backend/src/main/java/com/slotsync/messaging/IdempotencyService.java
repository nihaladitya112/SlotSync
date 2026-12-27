package com.slotsync.messaging;

import com.slotsync.entity.ProcessedMessage;
import com.slotsync.repository.ProcessedMessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Guarantees idempotent message processing across RabbitMQ consumers.
 * Because RabbitMQ delivers at-least-once, duplicate messages can occur on retries or network hiccups.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class IdempotencyService {

    private final ProcessedMessageRepository processedMessageRepository;

    @Transactional
    public boolean tryMarkProcessed(String messageId, String consumerName) {
        if (messageId == null || messageId.isBlank()) {
            return true;
        }
        if (processedMessageRepository.existsByMessageIdAndConsumerName(messageId, consumerName)) {
            log.info("Duplicate message skipped: messageId={}, consumer={}", messageId, consumerName);
            return false;
        }
        processedMessageRepository.save(ProcessedMessage.builder()
                .messageId(messageId)
                .consumerName(consumerName)
                .build());
        return true;
    }
}
