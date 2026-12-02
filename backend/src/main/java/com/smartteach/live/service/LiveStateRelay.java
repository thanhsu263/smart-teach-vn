package com.smartteach.live.service;

import com.smartteach.live.dto.LiveState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Every instance listens to the Redis channel and forwards each state to the WebSocket clients
 * connected to it. So a player on instance B sees what the teacher did on instance A.
 */
@Slf4j
@Component
class LiveStateRelay implements MessageListener {

    private final SimpMessagingTemplate messaging;
    private final JsonMapper json;

    LiveStateRelay(RedisMessageListenerContainer container, SimpMessagingTemplate messaging, JsonMapper json) {
        this.messaging = messaging;
        this.json = json;
        container.addMessageListener(this, new ChannelTopic(LiveRoomStore.CHANNEL));
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            LiveState state = json.readValue(message.getBody(), LiveState.class);
            messaging.convertAndSend(LiveService.TOPIC_PREFIX + state.pin(), state);
        } catch (RuntimeException e) {
            log.warn("Could not forward a live state", e);
        }
    }
}
