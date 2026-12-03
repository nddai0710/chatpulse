package vn.daijava.controller.request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import vn.daijava.common.ConversationType;

import java.io.Serializable;
import java.util.List;

@Getter
@Setter
@ToString
public class ConversationCreationRequest implements Serializable {

    private String name;

    private String avatarUrl;

    private String description;

    @NotNull(message = "Conversation type must not be null")
    private ConversationType type;

    @NotNull(message = "Participant user IDs must not be null")
    private List<Long> memberIds;
}
