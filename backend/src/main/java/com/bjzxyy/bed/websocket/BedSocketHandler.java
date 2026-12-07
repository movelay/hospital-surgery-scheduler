package com.bjzxyy.bed.websocket;

import com.bjzxyy.bed.security.JwtService;
import com.bjzxyy.bed.service.UserDirectory;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

@Component
@RequiredArgsConstructor
public class BedSocketHandler extends TextWebSocketHandler {
    private final BedBoardHub hub;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        hub.add(session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        hub.remove(session);
    }

    @Component
    @RequiredArgsConstructor
    public static class AuthInterceptor implements HandshakeInterceptor {
        private final JwtService jwtService;
        private final UserDirectory userDirectory;

        @Override
        public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                       WebSocketHandler wsHandler, Map<String, Object> attributes) {
            String query = request.getURI().getQuery();
            if (query == null) {
                return false;
            }
            String token = null;
            for (String part : query.split("&")) {
                if (part.startsWith("token=")) {
                    token = java.net.URLDecoder.decode(part.substring(6), java.nio.charset.StandardCharsets.UTF_8);
                }
            }
            if (token == null || token.isBlank()) {
                return false;
            }
            try {
                Claims claims = jwtService.parse(token);
                Number uid = claims.get("uid", Number.class);
                Number version = claims.get("sv", Number.class);
                if (uid == null || version == null) {
                    return false;
                }
                var user = userDirectory.load(uid.longValue(), null);
                return user != null && user.enabled() && user.sessionVersion() == version.intValue();
            } catch (Exception ex) {
                return false;
            }
        }

        @Override
        public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Exception exception) {
        }
    }
}
