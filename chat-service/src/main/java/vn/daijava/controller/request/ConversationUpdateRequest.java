package vn.daijava.controller.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.io.Serializable;

@Getter
@Setter
@ToString
public class ConversationUpdateRequest implements Serializable {

    @NotNull(message = "id must not be null")
    @Min(value = 1, message = "id must be greater than 0")
    private Long id;

    @NotBlank(message = "Conversation name must not be blank")
    private String name;

    private String avatarUrl;

    private String description;
}
