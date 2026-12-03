package vn.daijava.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.daijava.common.ConversationType;
import vn.daijava.common.MemberRole;
import vn.daijava.common.MessageReadStatus;
import vn.daijava.common.MessageStatus;
import vn.daijava.common.MessageType;
import vn.daijava.controller.request.MessageCreationRequest;
import vn.daijava.controller.request.MessageUpdateRequest;
import vn.daijava.controller.response.MessagePageResponse;
import vn.daijava.controller.response.MessageResponse;
import vn.daijava.controller.response.ReactionResponse;
import vn.daijava.controller.response.ReplyMessageSummaryResponse;
import vn.daijava.exception.InvalidDataException;
import vn.daijava.exception.ResourceNotFoundException;
import vn.daijava.model.*;
import vn.daijava.repository.*;
import vn.daijava.service.MessageService;

import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j(topic = "MESSAGE-SERVICE")
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final MessageRepository messageRepository;
    private final MessageStatusRepository messageStatusRepository;
    private final MessageReactionRepository messageReactionRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository conversationMemberRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    @Override
    public MessagePageResponse findMessagesByConversation(Long currentUserId, Long conversationId, int page, int size) {
        log.info("Find messages for conversation: {} by user: {}", conversationId, currentUserId);

        validateMembership(conversationId, currentUserId);

        int pageNo = page > 0 ? page - 1 : 0;
        Pageable pageable = PageRequest.of(pageNo, size);

        Page<MessageEntity> messagePage = messageRepository
                .findByConversationIdAndStatusOrderByCreatedAtDesc(conversationId, MessageStatus.SENT, pageable);

        List<Long> msgIds = messagePage.stream().map(MessageEntity::getId).toList();
        Map<Long, List<ReactionResponse>> reactionsMap = getReactionsMap(msgIds, currentUserId);

        List<MessageResponse> list = messagePage.stream()
                .map(m -> mapToMessageResponse(m, reactionsMap.getOrDefault(m.getId(), Collections.emptyList())))
                .toList();

        MessagePageResponse response = new MessagePageResponse();
        response.setPageNumber(page);
        response.setPageSize(size);
        response.setTotalElements(messagePage.getTotalElements());
        response.setTotalPages(messagePage.getTotalPages());
        response.setMessages(list);
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageResponse save(Long senderId, MessageCreationRequest req) {
        log.info("Sending message to conversation {} by user {}", req.getConversationId(), senderId);

        validateMembership(req.getConversationId(), senderId);

        ConversationEntity conversation = conversationRepository.findById(req.getConversationId())
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));
        UserEntity sender = userRepository.findById(senderId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        MessageEntity message = new MessageEntity();
        message.setConversation(conversation);
        message.setSender(sender);
        message.setContent(req.getContent());
        message.setType(req.getType() != null ? req.getType() : MessageType.TEXT);
        message.setStatus(MessageStatus.SENT);

        if (req.getReplyToMessageId() != null) {
            MessageEntity replyTo = messageRepository.findById(req.getReplyToMessageId())
                    .orElseThrow(() -> new ResourceNotFoundException("Reply target message not found"));
            if (!replyTo.getConversation().getId().equals(req.getConversationId())) {
                throw new InvalidDataException("Cannot reply to a message from a different conversation");
            }
            message.setReplyTo(replyTo);
        }

        MessageEntity saved = messageRepository.save(message);

        // Record initial status for sender as READ
        MessageStatusEntity senderStatus = MessageStatusEntity.builder()
                .message(saved)
                .user(sender)
                .status(MessageReadStatus.READ)
                .readAt(new Date())
                .build();
        messageStatusRepository.save(senderStatus);

        MessageResponse response = mapToMessageResponse(saved, Collections.emptyList());

        // Broadcast real-time message via STOMP to all subscribers of this conversation
        messagingTemplate.convertAndSend("/topic/conversation/" + req.getConversationId(), response);
        log.info("Broadcasted message {} to /topic/conversation/{}", saved.getId(), req.getConversationId());

        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long currentUserId, Long messageId) {
        log.info("Deleting message: {} by user: {}", messageId, currentUserId);

        MessageEntity message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found"));

        if (!message.getSender().getId().equals(currentUserId)) {
            throw new AccessDeniedException("You can only delete your own messages");
        }

        message.setStatus(MessageStatus.DELETED);
        messageRepository.save(message);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageResponse editMessage(Long currentUserId, Long messageId, MessageUpdateRequest req) {
        log.info("User {} editing message {}: {}", currentUserId, messageId, req.getContent());

        MessageEntity message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found"));

        if (!message.getSender().getId().equals(currentUserId)) {
            throw new AccessDeniedException("You can only edit your own messages");
        }

        if (message.getStatus() == MessageStatus.DELETED) {
            throw new InvalidDataException("Cannot edit a deleted message");
        }

        if (message.getType() != MessageType.TEXT) {
            throw new InvalidDataException("Only text messages can be edited");
        }

        message.setContent(req.getContent());
        message.setIsEdited(true);
        message.setUpdatedAt(new Date());

        MessageEntity updated = messageRepository.save(message);

        List<MessageReactionEntity> updatedReactions = messageReactionRepository.findByMessageId(messageId);
        List<ReactionResponse> reactionResponses = buildReactionResponseList(updatedReactions, currentUserId);
        MessageResponse response = mapToMessageResponse(updated, reactionResponses);

        // Broadcast edit event via STOMP to all clients in conversation
        Map<String, Object> editEvent = Map.of(
                "type", "MESSAGE_EDITED",
                "messageId", messageId,
                "conversationId", message.getConversation().getId(),
                "content", updated.getContent(),
                "isEdited", true,
                "updatedAt", updated.getUpdatedAt()
        );
        messagingTemplate.convertAndSend("/topic/conversation/" + message.getConversation().getId(), editEvent);

        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markAsRead(Long currentUserId, Long conversationId) {
        log.info("Marking messages as read in conversation: {} by user: {}", conversationId, currentUserId);

        validateMembership(conversationId, currentUserId);

        UserEntity user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + currentUserId));

        List<MessageEntity> unreadMessages = messageStatusRepository.findUnreadMessages(conversationId, currentUserId);
        if (unreadMessages.isEmpty()) {
            return;
        }

        Date now = new Date();
        List<MessageStatusEntity> statusEntities = new ArrayList<>();

        for (MessageEntity message : unreadMessages) {
            MessageStatusEntity status = messageStatusRepository
                    .findByMessageIdAndUserId(message.getId(), currentUserId)
                    .orElseGet(() -> MessageStatusEntity.builder()
                            .message(message)
                            .user(user)
                            .build());

            status.setStatus(MessageReadStatus.READ);
            status.setReadAt(now);
            statusEntities.add(status);
        }

        messageStatusRepository.saveAll(statusEntities);
        log.info("Marked {} messages as read in conversation {}", statusEntities.size(), conversationId);

        // Broadcast read receipt event to subscribers of this conversation
        Map<String, Object> readEvent = Map.of(
                "conversationId", conversationId,
                "userId", currentUserId,
                "readAt", now,
                "readCount", statusEntities.size()
        );
        messagingTemplate.convertAndSend("/topic/conversation/" + conversationId + "/read", readEvent);
    }

    @Override
    public MessagePageResponse searchMessages(Long currentUserId, Long conversationId, String keyword, int page, int size) {
        log.info("Searching messages in conversation: {} with keyword: '{}' by user: {}", conversationId, keyword, currentUserId);

        validateMembership(conversationId, currentUserId);

        int pageNo = page > 0 ? page - 1 : 0;
        Pageable pageable = PageRequest.of(pageNo, size);

        String searchKeyword = keyword == null ? "" : keyword.trim();
        Page<MessageEntity> messagePage = messageRepository
                .findByConversationIdAndStatusAndContentContainingIgnoreCaseOrderByCreatedAtDesc(
                        conversationId, MessageStatus.SENT, searchKeyword, pageable);

        List<Long> msgIds = messagePage.stream().map(MessageEntity::getId).toList();
        Map<Long, List<ReactionResponse>> reactionsMap = getReactionsMap(msgIds, currentUserId);

        List<MessageResponse> list = messagePage.stream()
                .map(m -> mapToMessageResponse(m, reactionsMap.getOrDefault(m.getId(), Collections.emptyList())))
                .toList();

        MessagePageResponse response = new MessagePageResponse();
        response.setPageNumber(page);
        response.setPageSize(size);
        response.setTotalElements(messagePage.getTotalElements());
        response.setTotalPages(messagePage.getTotalPages());
        response.setMessages(list);
        return response;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<ReactionResponse> reactMessage(Long currentUserId, Long messageId, String emoji) {
        log.info("User {} reacting to message {} with emoji {}", currentUserId, messageId, emoji);

        MessageEntity message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found"));

        if (message.getStatus() == MessageStatus.DELETED) {
            throw new InvalidDataException("Cannot react to deleted message");
        }

        validateMembership(message.getConversation().getId(), currentUserId);

        UserEntity user = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Optional<MessageReactionEntity> existingOpt = messageReactionRepository
                .findByMessageIdAndUserId(messageId, currentUserId);

        if (existingOpt.isPresent()) {
            MessageReactionEntity existing = existingOpt.get();
            if (existing.getEmoji().equals(emoji)) {
                // Toggle off
                messageReactionRepository.delete(existing);
            } else {
                // Update to new emoji
                existing.setEmoji(emoji);
                messageReactionRepository.save(existing);
            }
        } else {
            MessageReactionEntity newReaction = MessageReactionEntity.builder()
                    .message(message)
                    .user(user)
                    .emoji(emoji)
                    .build();
            messageReactionRepository.save(newReaction);
        }

        List<MessageReactionEntity> updated = messageReactionRepository.findByMessageId(messageId);
        List<ReactionResponse> responseList = buildReactionResponseList(updated, currentUserId);

        // Broadcast to WebSocket topic
        Map<String, Object> reactionEvent = Map.of(
                "messageId", messageId,
                "conversationId", message.getConversation().getId(),
                "userId", currentUserId,
                "username", user.getUsername(),
                "emoji", emoji,
                "reactions", responseList
        );
        messagingTemplate.convertAndSend("/topic/conversation/" + message.getConversation().getId() + "/reaction", reactionEvent);

        return responseList;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MessageResponse togglePinMessage(Long currentUserId, Long messageId) {
        log.info("User {} toggling pin for message {}", currentUserId, messageId);

        MessageEntity message = messageRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Message not found"));

        if (message.getStatus() == MessageStatus.DELETED) {
            throw new InvalidDataException("Cannot pin a deleted message");
        }

        ConversationEntity conversation = message.getConversation();
        validatePinPermission(conversation, currentUserId);

        boolean willPin = !Boolean.TRUE.equals(message.getIsPinned());
        message.setIsPinned(willPin);
        if (willPin) {
            message.setPinnedAt(new Date());
            message.setPinnedBy(currentUserId);
        } else {
            message.setPinnedAt(null);
            message.setPinnedBy(null);
        }

        MessageEntity saved = messageRepository.save(message);

        List<MessageReactionEntity> updatedReactions = messageReactionRepository.findByMessageId(messageId);
        List<ReactionResponse> reactionResponses = buildReactionResponseList(updatedReactions, currentUserId);
        MessageResponse response = mapToMessageResponse(saved, reactionResponses);

        // Broadcast pin event via STOMP to all subscribers of this conversation
        Map<String, Object> pinEvent = Map.of(
                "type", "MESSAGE_PINNED",
                "messageId", messageId,
                "conversationId", conversation.getId(),
                "isPinned", willPin,
                "pinnedAt", willPin && saved.getPinnedAt() != null ? saved.getPinnedAt() : "",
                "pinnedBy", willPin && saved.getPinnedBy() != null ? saved.getPinnedBy() : 0,
                "pinnedByUsername", willPin && response.getPinnedByUsername() != null ? response.getPinnedByUsername() : ""
        );
        messagingTemplate.convertAndSend("/topic/conversation/" + conversation.getId(), pinEvent);

        return response;
    }

    @Override
    public List<MessageResponse> findPinnedMessages(Long currentUserId, Long conversationId) {
        log.info("Finding pinned messages for conversation {} by user {}", conversationId, currentUserId);
        validateMembership(conversationId, currentUserId);

        List<MessageEntity> pinnedMessages = messageRepository
                .findByConversationIdAndStatusAndIsPinnedTrueOrderByPinnedAtDesc(conversationId, MessageStatus.SENT);

        List<Long> msgIds = pinnedMessages.stream().map(MessageEntity::getId).toList();
        Map<Long, List<ReactionResponse>> reactionsMap = getReactionsMap(msgIds, currentUserId);

        return pinnedMessages.stream()
                .map(m -> mapToMessageResponse(m, reactionsMap.getOrDefault(m.getId(), Collections.emptyList())))
                .toList();
    }

    private void validatePinPermission(ConversationEntity conversation, Long currentUserId) {
        if (conversation.getType() == ConversationType.GROUP) {
            ConversationMemberEntity member = conversationMemberRepository
                    .findByConversationIdAndUserId(conversation.getId(), currentUserId)
                    .orElseThrow(() -> new AccessDeniedException("You are not a member of this conversation"));
            if (member.getRole() != MemberRole.OWNER && member.getRole() != MemberRole.ADMIN) {
                throw new AccessDeniedException("Only OWNER or ADMIN can pin messages in a group");
            }
        } else {
            validateMembership(conversation.getId(), currentUserId);
        }
    }

    private Map<Long, List<ReactionResponse>> getReactionsMap(List<Long> messageIds, Long currentUserId) {
        if (messageIds == null || messageIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<MessageReactionEntity> allReactions = messageReactionRepository.findByMessageIdIn(messageIds);

        Map<Long, List<MessageReactionEntity>> byMessage = allReactions.stream()
                .collect(Collectors.groupingBy(r -> r.getMessage().getId()));

        Map<Long, List<ReactionResponse>> result = new HashMap<>();
        for (Long msgId : messageIds) {
            List<MessageReactionEntity> reactions = byMessage.getOrDefault(msgId, Collections.emptyList());
            result.put(msgId, buildReactionResponseList(reactions, currentUserId));
        }
        return result;
    }

    private List<ReactionResponse> buildReactionResponseList(List<MessageReactionEntity> reactions, Long currentUserId) {
        if (reactions == null || reactions.isEmpty()) {
            return Collections.emptyList();
        }
        Map<String, List<MessageReactionEntity>> byEmoji = reactions.stream()
                .collect(Collectors.groupingBy(MessageReactionEntity::getEmoji));

        List<ReactionResponse> list = new ArrayList<>();
        for (Map.Entry<String, List<MessageReactionEntity>> entry : byEmoji.entrySet()) {
            String emoji = entry.getKey();
            List<MessageReactionEntity> items = entry.getValue();
            boolean reactedByMe = currentUserId != null && items.stream()
                    .anyMatch(r -> r.getUser().getId().equals(currentUserId));
            List<String> usernames = items.stream()
                    .map(r -> r.getUser().getUsername())
                    .toList();

            list.add(ReactionResponse.builder()
                    .emoji(emoji)
                    .count(items.size())
                    .users(usernames)
                    .reactedByMe(reactedByMe)
                    .build());
        }
        return list;
    }

    private void validateMembership(Long conversationId, Long userId) {
        if (!conversationMemberRepository.existsByConversationIdAndUserId(conversationId, userId)) {
            throw new AccessDeniedException("You are not a member of this conversation");
        }
    }

    private MessageResponse mapToMessageResponse(MessageEntity entity, List<ReactionResponse> reactions) {
        ReplyMessageSummaryResponse replySummary = null;
        if (entity.getReplyTo() != null) {
            MessageEntity r = entity.getReplyTo();
            replySummary = ReplyMessageSummaryResponse.builder()
                    .id(r.getId())
                    .senderId(r.getSender().getId())
                    .senderUsername(r.getSender().getUsername())
                    .senderFullName(r.getSender().getFirstName() + " " + r.getSender().getLastName())
                    .content(r.getContent())
                    .type(r.getType())
                    .build();
        }

        String pinnedByUsername = null;
        if (entity.getPinnedBy() != null) {
            UserEntity pUser = userRepository.findById(entity.getPinnedBy()).orElse(null);
            if (pUser != null) {
                pinnedByUsername = pUser.getUsername();
            }
        }

        return MessageResponse.builder()
                .id(entity.getId())
                .conversationId(entity.getConversation().getId())
                .senderId(entity.getSender().getId())
                .senderUsername(entity.getSender().getUsername())
                .senderFullName(entity.getSender().getFirstName() + " " + entity.getSender().getLastName())
                .senderAvatarUrl(entity.getSender().getAvatarUrl())
                .content(entity.getContent())
                .type(entity.getType())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .isEdited(Boolean.TRUE.equals(entity.getIsEdited()))
                .isPinned(Boolean.TRUE.equals(entity.getIsPinned()))
                .pinnedAt(entity.getPinnedAt())
                .pinnedBy(entity.getPinnedBy())
                .pinnedByUsername(pinnedByUsername)
                .reactions(reactions != null ? reactions : Collections.emptyList())
                .replyTo(replySummary)
                .build();
    }
}
