package vn.daijava.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import vn.daijava.controller.response.UserResponse;
import vn.daijava.model.UserEntity;
import vn.daijava.repository.UserRepository;
import vn.daijava.service.OnlineStatusService;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
@Slf4j(topic = "ONLINE-STATUS-SERVICE")
public class OnlineStatusServiceImpl implements OnlineStatusService {

    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final Map<String, Date> activeUsers = new ConcurrentHashMap<>();

    @Override
    public void userConnected(String username) {
        if (username == null || username.isBlank()) return;

        activeUsers.put(username, new Date());
        log.info("User connected: {}", username);

        messagingTemplate.convertAndSend("/topic/user/status", Map.of(
                "username", username,
                "status", "ONLINE"
        ));
    }

    @Override
    public void userDisconnected(String username) {
        if (username == null || username.isBlank()) return;

        activeUsers.remove(username);
        Date now = new Date();
        log.info("User disconnected: {}", username);

        UserEntity userEntity = userRepository.findByUsername(username);
        if (userEntity != null) {
            userEntity.setLastSeenAt(now);
            userRepository.save(userEntity);
        }

        messagingTemplate.convertAndSend("/topic/user/status", Map.of(
                "username", username,
                "status", "OFFLINE",
                "lastSeenAt", now
        ));
    }

    @Override
    public boolean isUserOnline(String username) {
        return username != null && activeUsers.containsKey(username);
    }

    @Override
    public List<UserResponse> getOnlineUsers() {
        log.info("Getting all online users. Active count: {}", activeUsers.size());
        List<UserResponse> result = new ArrayList<>();
        for (String username : activeUsers.keySet()) {
            UserEntity user = userRepository.findByUsername(username);
            if (user != null) {
                result.add(UserResponse.builder()
                        .id(user.getId())
                        .firstName(user.getFirstName())
                        .lastName(user.getLastName())
                        .gender(user.getGender())
                        .birthday(user.getBirthday())
                        .username(user.getUsername())
                        .email(user.getEmail())
                        .phone(user.getPhone())
                        .avatarUrl(user.getAvatarUrl())
                        .lastSeenAt(user.getLastSeenAt())
                        .build());
            }
        }
        return result;
    }
}
