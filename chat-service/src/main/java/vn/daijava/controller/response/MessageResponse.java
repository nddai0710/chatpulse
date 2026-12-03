package vn.daijava.controller.response;

import lombok.*;
import vn.daijava.common.MessageStatus;
import vn.daijava.common.MessageType;

import java.io.Serializable;
import java.util.Date;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class MessageResponse implements Serializable {
    private Long id;
    private Long conversationId;
    private Long senderId;
    private String senderUsername;
    private String senderFullName;
    private String senderAvatarUrl;
    private String content;
    private MessageType type;
    private MessageStatus status;
    private Date createdAt;
    private Date updatedAt;
    private Boolean isEdited;
    private Boolean isPinned;
    private Date pinnedAt;
    private Long pinnedBy;
    private String pinnedByUsername;
    private java.util.List<ReactionResponse> reactions;
    private ReplyMessageSummaryResponse replyTo;
}
