package vn.daijava.controller.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import vn.daijava.common.MessageType;

import java.io.Serializable;

@Getter
@Setter
@ToString
public class MessageCreationRequest implements Serializable {

    @NotNull(message = "conversationId must not be null")
    private Long conversationId;

    @NotBlank(message = "content must not be blank")
    private String content;

    private MessageType type;

    private Long replyToMessageId;
}
