package vn.daijava.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import vn.daijava.model.UserEntity;
import vn.daijava.repository.UserRepository;

import vn.daijava.service.OnlineStatusService;

import java.security.Principal;

@Component
@RequiredArgsConstructor
@Slf4j(topic = "WEBSOCKET-EVENT-LISTENER")
public class WebSocketEventListener {

    private final OnlineStatusService onlineStatusService;

    @EventListener
    public void handleWebSocketConnectListener(SessionConnectedEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal user = headerAccessor.getUser();
        if (user != null) {
            String username = user.getName();
            log.info("User connected via WebSocket: {}", username);
            onlineStatusService.userConnected(username);
        }
    }

    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal user = headerAccessor.getUser();
        if (user != null) {
            String username = user.getName();
            log.info("User disconnected from WebSocket: {}", username);
            onlineStatusService.userDisconnected(username);
        }
    }

    public boolean isUserOnline(String username) {
        return onlineStatusService.isUserOnline(username);
    }
}
