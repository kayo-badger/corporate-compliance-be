package com.fw.finora.config.websocket;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class NotificationService {

    public static final String TOPIC = "/topic/notifications";

    private final SimpMessagingTemplate messagingTemplate;

    public NotificationService(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    public void send(String message) {
        messagingTemplate.convertAndSend(TOPIC, new Notification(message, Instant.now()));
    }

    public record Notification(String message, Instant time) {}
}
