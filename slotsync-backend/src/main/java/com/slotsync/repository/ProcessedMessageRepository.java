package com.slotsync.repository;

import com.slotsync.entity.ProcessedMessage;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedMessageRepository extends JpaRepository<ProcessedMessage, Long> {
    boolean existsByMessageIdAndConsumerName(String messageId, String consumerName);
}
