package com.flighttracker.stream;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.flighttracker.price.PriceUpdatedEvent;

/** Keeps the open Server-Sent Events connections and pushes live updates to them. */
@Component
public class SseHub {

    private static final Logger log = LoggerFactory.getLogger(SseHub.class);
    private static final long TIMEOUT_MS = 30 * 60 * 1000L;

    private final Map<Long, List<SseEmitter>> emitters = new ConcurrentHashMap<>();

    public SseEmitter register(Long userId) {
        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        List<SseEmitter> list = emitters.computeIfAbsent(userId, id -> new CopyOnWriteArrayList<>());
        list.add(emitter);
        Runnable cleanup = () -> list.remove(emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(e -> cleanup.run());
        send(emitter, "hello", Map.of("connected", true), list);
        return emitter;
    }

    public void sendToUser(Long userId, String event, Object data) {
        List<SseEmitter> list = emitters.get(userId);
        if (list != null) {
            list.forEach(e -> send(e, event, data, list));
        }
    }

    public void broadcast(String event, Object data) {
        emitters.values().forEach(list -> list.forEach(e -> send(e, event, data, list)));
    }

    public int connections() {
        return emitters.values().stream().mapToInt(List::size).sum();
    }

    /** Lets every connected browser refresh the chart of the route that just got a new price. */
    @TransactionalEventListener(fallbackExecution = true)
    public void onPriceUpdated(PriceUpdatedEvent event) {
        broadcast("price", event);
    }

    /** Keeps connections alive through proxies that close idle streams. */
    @Scheduled(fixedDelay = 25_000)
    public void heartbeat() {
        emitters.values().forEach(list -> list.forEach(e -> {
            try {
                e.send(SseEmitter.event().comment("keep-alive"));
            } catch (IOException | IllegalStateException ex) {
                list.remove(e);
            }
        }));
    }

    private void send(SseEmitter emitter, String event, Object data, List<SseEmitter> owner) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (IOException | IllegalStateException ex) {
            owner.remove(emitter);
            log.debug("Dropped a closed SSE connection: {}", ex.getMessage());
        }
    }
}
