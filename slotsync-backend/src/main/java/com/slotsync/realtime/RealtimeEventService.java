package com.slotsync.realtime;

import com.slotsync.dto.NotificationDto;
import com.slotsync.dto.SlotDtos.SlotResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Lightweight in-memory Server-Sent Events (SSE) hub for real-time updates:
 *  - Per-user notification streams (pushed when RabbitMQ consumers persist notifications)
 *  - Per-provider slot availability streams (pushed after booking/cancellation/slot edits commit)
 *
 * Uses TransactionSynchronization.afterCommit so clients never observe rolled-back changes.
 */
@Service
@Slf4j
public class RealtimeEventService {

    private static final long EMITTER_TIMEOUT_MS = 30L * 60L * 1000L; // 30 minutes

    private final Map<Long, List<SseEmitter>> userEmitters = new ConcurrentHashMap<>();
    private final Map<Long, List<SseEmitter>> providerSlotEmitters = new ConcurrentHashMap<>();

    public SseEmitter subscribeUserNotifications(Long userId) {
        return register(userEmitters, userId, "connected", Map.of("channel", "notifications"));
    }

    public SseEmitter subscribeProviderSlots(Long providerId) {
        return register(providerSlotEmitters, providerId, "connected", Map.of("channel", "slots", "providerId", providerId));
    }

    public void sendNotificationAfterCommit(Long userId, NotificationDto notification) {
        if (userId == null || notification == null) {
            return;
        }
        runAfterCommit(() -> broadcast(userEmitters, userId, "notification", notification));
    }

    public void sendSlotUpdateAfterCommit(Long providerId, SlotResponse slot) {
        if (providerId == null || slot == null) {
            return;
        }
        runAfterCommit(() -> broadcast(providerSlotEmitters, providerId, "slot-update", slot));
    }

    @Scheduled(fixedRate = 25000)
    public void sendHeartbeats() {
        sendHeartbeatToMap(userEmitters);
        sendHeartbeatToMap(providerSlotEmitters);
    }

    private SseEmitter register(Map<Long, List<SseEmitter>> registry, Long key, String eventName, Object payload) {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        registry.computeIfAbsent(key, k -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable cleanup = () -> removeEmitter(registry, key, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(ex -> cleanup.run());

        try {
            emitter.send(SseEmitter.event().name(eventName).data(payload));
        } catch (IOException ex) {
            cleanup.run();
        }
        return emitter;
    }

    private void broadcast(Map<Long, List<SseEmitter>> registry, Long key, String eventName, Object payload) {
        List<SseEmitter> emitters = registry.get(key);
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(eventName).data(payload));
            } catch (IOException | IllegalStateException ex) {
                removeEmitter(registry, key, emitter);
            }
        }
    }

    private void sendHeartbeatToMap(Map<Long, List<SseEmitter>> registry) {
        for (Map.Entry<Long, List<SseEmitter>> entry : registry.entrySet()) {
            Long key = entry.getKey();
            for (SseEmitter emitter : entry.getValue()) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (IOException | IllegalStateException ex) {
                    removeEmitter(registry, key, emitter);
                }
            }
        }
    }

    private void removeEmitter(Map<Long, List<SseEmitter>> registry, Long key, SseEmitter emitter) {
        List<SseEmitter> emitters = registry.get(key);
        if (emitters == null) {
            return;
        }
        emitters.remove(emitter);
        if (emitters.isEmpty()) {
            registry.remove(key, emitters);
        }
    }

    private void runAfterCommit(Runnable action) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
