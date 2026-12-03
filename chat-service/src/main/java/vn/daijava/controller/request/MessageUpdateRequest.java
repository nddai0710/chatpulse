package vn.daijava.controller.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.io.Serializable;

@Getter
@Setter
@ToString
public class MessageUpdateRequest implements Serializable {

    @NotBlank(message = "Message content must not be blank")
    private String content;
}

