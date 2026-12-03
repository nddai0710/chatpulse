package vn.daijava.controller.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
public class ReactionRequest implements Serializable {

    @NotBlank(message = "emoji must not be blank")
    private String emoji;
}

