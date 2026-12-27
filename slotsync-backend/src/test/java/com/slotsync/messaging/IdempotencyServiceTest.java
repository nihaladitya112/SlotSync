package com.slotsync.messaging;

import com.slotsync.entity.ProcessedMessage;
import com.slotsync.repository.ProcessedMessageRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IdempotencyServiceTest {

    @Mock private ProcessedMessageRepository repo;
    @InjectMocks private IdempotencyService service;

    @Test
    void firstDelivery_isProcessedAndSaved() {
        when(repo.existsByMessageIdAndConsumerName("msg-1", "audit-consumer")).thenReturn(false);
        assertTrue(service.tryMarkProcessed("msg-1", "audit-consumer"));
        verify(repo).save(any(ProcessedMessage.class));
    }

    @Test
    void duplicateDelivery_isSkipped() {
        when(repo.existsByMessageIdAndConsumerName("msg-1", "audit-consumer")).thenReturn(true);
        assertFalse(service.tryMarkProcessed("msg-1", "audit-consumer"));
        verify(repo, never()).save(any());
    }
}
