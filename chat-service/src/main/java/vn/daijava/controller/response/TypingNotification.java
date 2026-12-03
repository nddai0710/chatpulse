package vn.daijava.controller.response;

import lombok.*;

import java.io.Serializable;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class TypingNotification implements Serializable {
    private Long conversationId;
    private Long userId;
    private String username;
    private boolean typing;
}
