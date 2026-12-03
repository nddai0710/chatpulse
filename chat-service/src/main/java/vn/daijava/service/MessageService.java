package vn.daijava.service;

import vn.daijava.controller.request.MessageCreationRequest;
import vn.daijava.controller.request.MessageUpdateRequest;
import vn.daijava.controller.response.MessagePageResponse;
import vn.daijava.controller.response.MessageResponse;
import vn.daijava.controller.response.ReactionResponse;

import java.util.List;

public interface MessageService {

    MessagePageResponse findMessagesByConversation(Long currentUserId, Long conversationId, int page, int size);

    MessageResponse save(Long senderId, MessageCreationRequest req);

    MessageResponse editMessage(Long currentUserId, Long messageId, MessageUpdateRequest req);

    void delete(Long currentUserId, Long messageId);

    void markAsRead(Long currentUserId, Long conversationId);

    MessagePageResponse searchMessages(Long currentUserId, Long conversationId, String keyword, int page, int size);

    List<ReactionResponse> reactMessage(Long currentUserId, Long messageId, String emoji);

    MessageResponse togglePinMessage(Long currentUserId, Long messageId);

    List<MessageResponse> findPinnedMessages(Long currentUserId, Long conversationId);
}
