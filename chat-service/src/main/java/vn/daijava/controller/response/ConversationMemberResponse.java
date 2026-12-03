package vn.daijava.controller.response;

import lombok.*;
import vn.daijava.common.MemberRole;

import java.io.Serializable;
import java.util.Date;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ConversationMemberResponse implements Serializable {
    private Integer id;
    private Long userId;
    private String username;
    private String firstName;
    private String lastName;
    private String avatarUrl;
    private MemberRole role;
    private Date joinedAt;
}
