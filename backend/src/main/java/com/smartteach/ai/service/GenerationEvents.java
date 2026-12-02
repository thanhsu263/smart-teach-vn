package com.smartteach.ai.service;

import com.smartteach.ai.dto.GenerationResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Open Server-Sent Events streams per job. Each event carries the whole job, so a client that
 * connects late or misses one still ends up with the right state. The job may run on another
 * backend instance than the one holding the stream, so updates go through a Redis channel that
 * every instance listens to; each instance only writes to its own streams.
 */
@Slf4j
@Component
public class GenerationEvents implements MessageListener {

    static final Duration TIMEOUT = Duration.ofMinutes(10);
    static final String EVENT_NAME = "job";
    static final String CHANNEL = "ai:jobs";

    private final Map<Long, List<SseEmitter>> emitters = new ConcurrentHashMap<>();
    private final StringRedisTemplate redis;
    private final JsonMapper json;

    public GenerationEvents(StringRedisTemplate redis, JsonMapper json, RedisMessageListenerContainer container) {
        this.redis = redis;
        this.json = json;
        container.addMessageListener(this, new ChannelTopic(CHANNEL));
    }

    /** Registers first, then sends the current state, so no change can slip in between. */
    public SseEmitter subscribe(Long jobId, Supplier<GenerationResponse> current) {
        SseEmitter emitter = new SseEmitter(TIMEOUT.toMillis());
        emitters.compute(jobId, (id, list) -> {
            List<SseEmitter> open = list == null ? new CopyOnWriteArrayList<>() : list;
            open.add(emitter);
            return open;
        });
        emitter.onCompletion(() -> remove(jobId, emitter));
        emitter.onTimeout(() -> remove(jobId, emitter));
        emitter.onError(error -> remove(jobId, emitter));
        send(jobId, emitter, current.get());
        return emitter;
    }

    /** Tells every instance; each one then updates the streams it holds (see {@link #onMessage}). */
    public void publish(GenerationResponse job) {
        redis.convertAndSend(CHANNEL, json.writeValueAsString(job));
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        GenerationResponse job;
        try {
            job = json.readValue(message.getBody(), GenerationResponse.class);
        } catch (RuntimeException e) {
            log.warn("Could not read an AI job event", e);
            return;
        }
        List<SseEmitter> list = emitters.get(job.id());
        if (list != null) {
            list.forEach(emitter -> send(job.id(), emitter, job));
        }
    }

    private void send(Long jobId, SseEmitter emitter, GenerationResponse job) {
        try {
            emitter.send(SseEmitter.event().name(EVENT_NAME).data(job));
            if (job.status().isFinished()) {
                emitter.complete();
                remove(jobId, emitter);
            }
        } catch (IOException | IllegalStateException e) {
            // The browser went away (or the emitter already completed); nothing left to tell it.
            remove(jobId, emitter);
        }
    }

    private void remove(Long jobId, SseEmitter emitter) {
        emitters.computeIfPresent(jobId, (id, list) -> {
            list.remove(emitter);
            return list.isEmpty() ? null : list;
        });
    }

    int openCount() {
        return emitters.values().stream().mapToInt(List::size).sum();
    }
}
