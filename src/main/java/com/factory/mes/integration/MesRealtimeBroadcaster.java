package com.factory.mes.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * WebSocket Handler đẩy sự kiện máy móc (PLC/MQTT/TCP/HR) real-time xuống màn hình Dashboard.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MesRealtimeBroadcaster extends TextWebSocketHandler {

    private static final int MAX_HISTORY = 50;

    private final ObjectMapper objectMapper;
    private final Set<WebSocketSession> sessions = new CopyOnWriteArraySet<>();
    private final Deque<MachineEventMessage> recentEvents = new ConcurrentLinkedDeque<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.add(session);
        log.info("WebSocket client connected: {} (active={})", session.getId(), sessions.size());
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session);
        log.info("WebSocket client disconnected: {} (active={})", session.getId(), sessions.size());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        sessions.remove(session);
        log.warn("WebSocket transport error on {}: {}", session.getId(), exception.getMessage());
    }

    public void broadcast(MachineEventMessage event) {
        recentEvents.addFirst(event);
        while (recentEvents.size() > MAX_HISTORY) {
            recentEvents.removeLast();
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(event);
        } catch (Exception e) {
            log.error("Không thể serialize MachineEventMessage: {}", e.getMessage());
            return;
        }
        TextMessage textMessage = new TextMessage(json);
        for (WebSocketSession session : sessions) {
            if (!session.isOpen()) {
                sessions.remove(session);
                continue;
            }
            try {
                synchronized (session) {
                    session.sendMessage(textMessage);
                }
            } catch (IOException e) {
                sessions.remove(session);
                log.warn("Gửi WebSocket thất bại tới {}: {}", session.getId(), e.getMessage());
            }
        }
    }

    public int getActiveClientCount() {
        return sessions.size();
    }

    public List<MachineEventMessage> getRecentEvents() {
        return new ArrayList<>(recentEvents);
    }
}
