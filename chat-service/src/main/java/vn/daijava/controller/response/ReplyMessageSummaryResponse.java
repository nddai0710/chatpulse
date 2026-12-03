package vn.daijava.controller.response;

import lombok.*;
import vn.daijava.common.MessageType;

import java.io.Serializable;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReplyMessageSummaryResponse implements Serializable {

    private Long id;
    private Long senderId;
    private String senderUsername;
    private String senderFullName;
    private String content;
    private MessageType type;
}

