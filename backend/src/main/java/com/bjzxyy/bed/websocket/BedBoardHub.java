package com.bjzxyy.bed.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class BedBoardHub {
    private final ObjectMapper objectMapper;
    private final Set<WebSocketSession> sessions = ConcurrentHashMap.newKeySet();

    public void add(WebSocketSession session) {
        sessions.add(session);
    }

    public void remove(WebSocketSession session) {
        sessions.remove(session);
    }

    public void publish(long version, Long bedId, String baseStatus, String displayStatus, int overlay) {
        try {
            String json = objectMapper.writeValueAsString(Map.of(
                    "type", "bed",
                    "version", version,
                    "bedId", bedId == null ? 0L : bedId,
                    "baseStatus", baseStatus == null ? "" : baseStatus,
                    "displayStatus", displayStatus == null ? "" : displayStatus,
                    "expectedDischarge", overlay));
            TextMessage message = new TextMessage(json);
            for (WebSocketSession session : sessions) {
                if (!session.isOpen()) {
                    sessions.remove(session);
                    continue;
                }
                try {
                    synchronized (session) {
                        session.sendMessage(message);
                    }
                } catch (Exception ex) {
                    sessions.remove(session);
                }
            }
        } catch (Exception ex) {
            log.warn("bed board publish failed");
        }
    }
}
