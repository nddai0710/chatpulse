package vn.daijava.controller.response;

import lombok.*;

import java.io.Serializable;
import java.util.List;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ReactionResponse implements Serializable {

    private String emoji;
    private int count;
    private List<String> users;
    private boolean reactedByMe;
}

