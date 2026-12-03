package vn.daijava.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import vn.daijava.controller.request.MessageCreationRequest;
import vn.daijava.controller.response.TypingNotification;
import vn.daijava.model.UserEntity;
import vn.daijava.repository.UserRepository;
import vn.daijava.service.MessageService;

@Controller
@RequiredArgsConstructor
@Slf4j(topic = "WEBSOCKET-CHAT-CONTROLLER")
public class WebSocketChatController {

    private final MessageService messageService;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    @MessageMapping("/chat.sendMessage")
    public void sendMessage(@Payload MessageCreationRequest request, Authentication authentication) {
        if (authentication == null) {
            log.error("Unauthenticated websocket message attempt");
            return;
        }
        UserEntity sender = userRepository.findByUsername(authentication.getName());
        log.info("WebSocket incoming message from user: {}", sender.getUsername());
        messageService.save(sender.getId(), request);
    }

    @MessageMapping("/chat.typing")
    public void typingIndicator(@Payload TypingNotification typingNotification, Authentication authentication) {
        if (authentication == null) {
            return;
        }
        UserEntity user = userRepository.findByUsername(authentication.getName());
        typingNotification.setUserId(user.getId());
        typingNotification.setUsername(user.getUsername());

        messagingTemplate.convertAndSend(
                "/topic/conversation/" + typingNotification.getConversationId() + "/typing",
                typingNotification
        );
    }

    @MessageMapping("/chat.markRead")
    public void markRead(@Payload java.util.Map<String, Object> payload, Authentication authentication) {
        if (authentication == null) {
            return;
        }
        UserEntity user = userRepository.findByUsername(authentication.getName());
        if (user != null && payload.containsKey("conversationId")) {
            Long conversationId = Long.valueOf(payload.get("conversationId").toString());
            log.info("WebSocket markRead received for conversation: {} by user: {}", conversationId, user.getUsername());
            messageService.markAsRead(user.getId(), conversationId);
        }
    }

    @MessageMapping("/chat.react")
    public void reactMessage(@Payload java.util.Map<String, Object> payload, Authentication authentication) {
        if (authentication == null) {
            return;
        }
        UserEntity user = userRepository.findByUsername(authentication.getName());
        if (user != null && payload.containsKey("messageId") && payload.containsKey("emoji")) {
            Long messageId = Long.valueOf(payload.get("messageId").toString());
            String emoji = payload.get("emoji").toString();
            log.info("WebSocket react received for message: {} with emoji: {} by user: {}", messageId, emoji, user.getUsername());
            messageService.reactMessage(user.getId(), messageId, emoji);
        }
    }
}
