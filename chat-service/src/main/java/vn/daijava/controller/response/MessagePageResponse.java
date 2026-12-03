package vn.daijava.controller.response;

import lombok.*;

import java.io.Serializable;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessagePageResponse extends PageResponseAbstract implements Serializable {
    private List<MessageResponse> messages;
}
