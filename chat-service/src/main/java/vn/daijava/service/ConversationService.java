package vn.daijava.service;

import vn.daijava.common.MemberRole;
import vn.daijava.controller.request.ConversationCreationRequest;
import vn.daijava.controller.request.ConversationUpdateRequest;
import vn.daijava.controller.response.ConversationPageResponse;
import vn.daijava.controller.response.ConversationResponse;

public interface ConversationService {

    ConversationPageResponse findUserConversations(Long userId, int page, int size);

    ConversationResponse findById(Long id);

    long save(Long currentUserId, ConversationCreationRequest req);

    void update(Long currentUserId, ConversationUpdateRequest req);

    void delete(Long currentUserId, Long conversationId);

    void addMember(Long currentUserId, Long conversationId, Long targetUserId);

    void removeMember(Long currentUserId, Long conversationId, Long targetUserId);

    void leave(Long currentUserId, Long conversationId, Long newOwnerId);

    void changeMemberRole(Long currentUserId, Long conversationId, Long targetUserId, MemberRole role);
}
