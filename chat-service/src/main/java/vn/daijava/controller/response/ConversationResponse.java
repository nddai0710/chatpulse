package vn.daijava.controller.response;

import lombok.*;
import vn.daijava.common.ConversationStatus;
import vn.daijava.common.ConversationType;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ConversationResponse implements Serializable {
    private Long id;
    private String name;
    private String avatarUrl;
    private String description;
    private ConversationType type;
    private ConversationStatus status;
    private Long createdBy;
    private Date createdAt;
    private String lastMessage;
    private Date lastMessageTime;
    private Long unreadCount;
    private List<ConversationMemberResponse> members;
}
