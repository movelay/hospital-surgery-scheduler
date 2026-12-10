package com.bjzxyy.bed.websocket;

import com.bjzxyy.bed.config.AppProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.util.Arrays;

@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class BedSocketConfig implements WebSocketConfigurer {
    private final BedSocketHandler handler;
    private final BedSocketHandler.AuthInterceptor authInterceptor;
    private final AppProperties properties;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        String[] origins = Arrays.stream(properties.getCorsOrigins().split(","))
                .map(String::trim).filter(item -> !item.isEmpty()).toArray(String[]::new);
        registry.addHandler(handler, "/ws/beds").addInterceptors(authInterceptor).setAllowedOrigins(origins);
    }
}
