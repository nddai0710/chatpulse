package vn.daijava.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.daijava.common.ConversationStatus;
import vn.daijava.common.ConversationType;
import vn.daijava.common.MemberRole;
import vn.daijava.common.MessageStatus;
import vn.daijava.controller.request.ConversationCreationRequest;
import vn.daijava.controller.request.ConversationUpdateRequest;
import vn.daijava.controller.response.ConversationMemberResponse;
import vn.daijava.controller.response.ConversationPageResponse;
import vn.daijava.controller.response.ConversationResponse;
import vn.daijava.exception.InvalidDataException;
import vn.daijava.exception.ResourceNotFoundException;
import vn.daijava.model.ConversationEntity;
import vn.daijava.model.ConversationMemberEntity;
import vn.daijava.model.MessageEntity;
import vn.daijava.model.UserEntity;
import vn.daijava.repository.ConversationMemberRepository;
import vn.daijava.repository.ConversationRepository;
import vn.daijava.repository.MessageRepository;
import vn.daijava.repository.MessageStatusRepository;
import vn.daijava.repository.UserRepository;
import vn.daijava.service.ConversationService;

import java.util.*;

@Service
@Slf4j(topic = "CONVERSATION-SERVICE")
@RequiredArgsConstructor
public class ConversationServiceImpl implements ConversationService {

    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository conversationMemberRepository;
    private final MessageRepository messageRepository;
    private final MessageStatusRepository messageStatusRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    @Override
    public ConversationPageResponse findUserConversations(Long userId, int page, int size) {
        log.info("Find conversations for user: {}", userId);

        int pageNo = page > 0 ? page - 1 : 0;
        Pageable pageable = PageRequest.of(pageNo, size, Sort.by(Sort.Direction.DESC, "updatedAt"));

        Page<ConversationEntity> conversationPage = conversationRepository.findConversationsByUserId(userId, pageable);

        List<ConversationResponse> list = conversationPage.stream()
                .map(c -> mapToConversationResponse(c, userId))
                .toList();

        ConversationPageResponse response = new ConversationPageResponse();
        response.setPageNumber(page);
        response.setPageSize(size);
        response.setTotalElements(conversationPage.getTotalElements());
        response.setTotalPages(conversationPage.getTotalPages());
        response.setConversations(list);
        return response;
    }

    @Override
    public ConversationResponse findById(Long id) {
        log.info("Find conversation by id: {}", id);
        ConversationEntity entity = getConversationEntity(id);
        return mapToConversationResponse(entity, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public long save(Long currentUserId, ConversationCreationRequest req) {
        log.info("Creating conversation: {}", req);

        UserEntity creator = getUserEntity(currentUserId);

        ConversationEntity conversation = new ConversationEntity();
        conversation.setName(req.getName());
        conversation.setAvatarUrl(req.getAvatarUrl());
        conversation.setDescription(req.getDescription());
        conversation.setType(req.getType());
        conversation.setStatus(ConversationStatus.ACTIVE);
        conversation.setCreatedBy(currentUserId);

        ConversationEntity saved = conversationRepository.save(conversation);

        // Add creator as OWNER
        ConversationMemberEntity ownerMember = ConversationMemberEntity.builder()
                .conversation(saved)
                .user(creator)
                .role(MemberRole.OWNER)
                .joinedAt(new Date())
                .build();
        conversationMemberRepository.save(ownerMember);

        List<UserEntity> participants = new ArrayList<>();
        participants.add(creator);

        // Add other members
        if (req.getMemberIds() != null) {
            for (Long memberId : req.getMemberIds()) {
                if (!memberId.equals(currentUserId)) {
                    UserEntity memberUser = getUserEntity(memberId);
                    ConversationMemberEntity member = ConversationMemberEntity.builder()
                            .conversation(saved)
                            .user(memberUser)
                            .role(MemberRole.MEMBER)
                            .joinedAt(new Date())
                            .build();
                    conversationMemberRepository.save(member);
                    participants.add(memberUser);
                }
            }
        }

        for (UserEntity participant : participants) {
            pushConversationToUser(saved, participant, "CONVERSATION_CREATED");
        }

        return saved.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long currentUserId, ConversationUpdateRequest req) {
        log.info("Updating conversation: {}", req);

        ConversationEntity conversation = getConversationEntity(req.getId());
        validateAdminOrOwner(conversation.getId(), currentUserId);

        conversation.setName(req.getName());
        if (req.getAvatarUrl() != null) {
            conversation.setAvatarUrl(req.getAvatarUrl());
        }
        if (req.getDescription() != null) {
            conversation.setDescription(req.getDescription());
        }
        conversationRepository.save(conversation);

        messagingTemplate.convertAndSend("/topic/conversation/" + conversation.getId(), Map.of(
                "type", "CONVERSATION_UPDATED",
                "conversationId", conversation.getId(),
                "name", conversation.getName() != null ? conversation.getName() : "",
                "avatarUrl", conversation.getAvatarUrl() != null ? conversation.getAvatarUrl() : "",
                "description", conversation.getDescription() != null ? conversation.getDescription() : ""
        ));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long currentUserId, Long conversationId) {
        log.info("Deleting conversation: {}", conversationId);

        ConversationEntity conversation = getConversationEntity(conversationId);
        validateOwner(conversation.getId(), currentUserId);

        conversation.setStatus(ConversationStatus.INACTIVE);
        conversationRepository.save(conversation);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addMember(Long currentUserId, Long conversationId, Long targetUserId) {
        log.info("Adding user {} to conversation {}", targetUserId, conversationId);

        ConversationEntity conversation = getConversationEntity(conversationId);
        validateAdminOrOwner(conversationId, currentUserId);

        if (conversationMemberRepository.existsByConversationIdAndUserId(conversationId, targetUserId)) {
            throw new InvalidDataException("Người dùng này đã là thành viên của cuộc trò chuyện");
        }

        UserEntity targetUser = getUserEntity(targetUserId);
        ConversationMemberEntity newMember = ConversationMemberEntity.builder()
                .conversation(conversation)
                .user(targetUser)
                .role(MemberRole.MEMBER)
                .joinedAt(new Date())
                .build();

        conversationMemberRepository.save(newMember);
        pushConversationToUser(conversation, targetUser, "CONVERSATION_CREATED");

        messagingTemplate.convertAndSend("/topic/conversation/" + conversationId, Map.of(
                "type", "MEMBER_ADDED",
                "conversationId", conversationId,
                "userId", targetUserId,
                "username", targetUser.getUsername()
        ));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeMember(Long currentUserId, Long conversationId, Long targetUserId) {
        log.info("Removing user {} from conversation {}", targetUserId, conversationId);

        getConversationEntity(conversationId);
        if (currentUserId.equals(targetUserId)) {
            leave(currentUserId, conversationId, null);
            return;
        }

        validateAdminOrOwner(conversationId, currentUserId);

        ConversationMemberEntity currentMember = conversationMemberRepository
                .findByConversationIdAndUserId(conversationId, currentUserId)
                .orElseThrow(() -> new AccessDeniedException("Bạn không phải thành viên của cuộc trò chuyện này"));

        ConversationMemberEntity targetMember = conversationMemberRepository
                .findByConversationIdAndUserId(conversationId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thành viên trong cuộc trò chuyện"));

        if (targetMember.getRole() == MemberRole.OWNER) {
            throw new AccessDeniedException("Không thể xóa trưởng nhóm khỏi cuộc trò chuyện");
        }

        if (currentMember.getRole() == MemberRole.ADMIN && targetMember.getRole() == MemberRole.ADMIN) {
            throw new AccessDeniedException("Quản trị viên không thể xóa quản trị viên khác");
        }

        conversationMemberRepository.delete(targetMember);

        messagingTemplate.convertAndSend("/topic/conversation/" + conversationId, Map.of(
                "type", "MEMBER_REMOVED",
                "conversationId", conversationId,
                "userId", targetUserId
        ));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void leave(Long currentUserId, Long conversationId, Long newOwnerId) {
        log.info("User {} leaving conversation {}, newOwnerId: {}", currentUserId, conversationId, newOwnerId);

        ConversationEntity conversation = getConversationEntity(conversationId);
        ConversationMemberEntity currentMember = conversationMemberRepository
                .findByConversationIdAndUserId(conversationId, currentUserId)
                .orElseThrow(() -> new AccessDeniedException("Bạn không phải thành viên của cuộc trò chuyện này"));

        List<ConversationMemberEntity> members = conversationMemberRepository.findByConversationId(conversationId);

        if (members.size() <= 1) {
            conversation.setStatus(ConversationStatus.INACTIVE);
            conversationRepository.save(conversation);
            conversationMemberRepository.delete(currentMember);
            return;
        }

        if (currentMember.getRole() == MemberRole.OWNER) {
            ConversationMemberEntity successor = null;
            if (newOwnerId != null && !newOwnerId.equals(currentUserId)) {
                successor = conversationMemberRepository
                        .findByConversationIdAndUserId(conversationId, newOwnerId)
                        .orElseThrow(() -> new InvalidDataException("Người được chỉ định làm trưởng nhóm không phải thành viên của cuộc trò chuyện"));
            } else {
                successor = members.stream()
                        .filter(m -> !m.getUser().getId().equals(currentUserId))
                        .filter(m -> m.getRole() == MemberRole.ADMIN)
                        .findFirst()
                        .orElse(null);

                if (successor == null) {
                    successor = members.stream()
                            .filter(m -> !m.getUser().getId().equals(currentUserId))
                            .findFirst()
                            .orElse(null);
                }
            }

            if (successor != null) {
                successor.setRole(MemberRole.OWNER);
                conversationMemberRepository.save(successor);
            }
        }

        conversationMemberRepository.delete(currentMember);

        messagingTemplate.convertAndSend("/topic/conversation/" + conversationId, Map.of(
                "type", "MEMBER_LEFT",
                "conversationId", conversationId,
                "userId", currentUserId
        ));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changeMemberRole(Long currentUserId, Long conversationId, Long targetUserId, MemberRole role) {
        log.info("User {} changing role of user {} to {} in conversation {}", currentUserId, targetUserId, role, conversationId);

        getConversationEntity(conversationId);

        ConversationMemberEntity currentMember = conversationMemberRepository
                .findByConversationIdAndUserId(conversationId, currentUserId)
                .orElseThrow(() -> new AccessDeniedException("Bạn không phải thành viên của cuộc trò chuyện này"));

        if (currentMember.getRole() != MemberRole.OWNER) {
            throw new AccessDeniedException("Chỉ trưởng nhóm mới có quyền thay đổi vai trò thành viên");
        }

        if (currentUserId.equals(targetUserId)) {
            throw new InvalidDataException("Không thể tự thay đổi vai trò của chính mình");
        }

        ConversationMemberEntity targetMember = conversationMemberRepository
                .findByConversationIdAndUserId(conversationId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thành viên trong cuộc trò chuyện"));

        if (role == MemberRole.OWNER) {
            // Transfer ownership: current owner becomes ADMIN, target becomes OWNER
            currentMember.setRole(MemberRole.ADMIN);
            conversationMemberRepository.save(currentMember);

            targetMember.setRole(MemberRole.OWNER);
            conversationMemberRepository.save(targetMember);
        } else {
            targetMember.setRole(role);
            conversationMemberRepository.save(targetMember);
        }

        messagingTemplate.convertAndSend("/topic/conversation/" + conversationId, Map.of(
                "type", "ROLE_CHANGED",
                "conversationId", conversationId,
                "targetUserId", targetUserId,
                "newRole", role.name()
        ));
    }

    private ConversationEntity getConversationEntity(Long id) {
        return conversationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cuộc trò chuyện"));
    }

    private UserEntity getUserEntity(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng (ID: " + id + ")"));
    }

    private void validateAdminOrOwner(Long conversationId, Long userId) {
        ConversationMemberEntity member = conversationMemberRepository
                .findByConversationIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new AccessDeniedException("Bạn không phải thành viên của cuộc trò chuyện này"));

        if (member.getRole() != MemberRole.OWNER && member.getRole() != MemberRole.ADMIN) {
            throw new AccessDeniedException("Chỉ trưởng nhóm hoặc quản trị viên mới có thể thực hiện thao tác này");
        }
    }

    private void validateOwner(Long conversationId, Long userId) {
        ConversationMemberEntity member = conversationMemberRepository
                .findByConversationIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new AccessDeniedException("Bạn không phải thành viên của cuộc trò chuyện này"));

        if (member.getRole() != MemberRole.OWNER) {
            throw new AccessDeniedException("Chỉ trưởng nhóm mới có quyền xóa cuộc trò chuyện");
        }
    }

    private void pushConversationToUser(ConversationEntity conversation, UserEntity targetUser, String eventType) {
        if (targetUser == null || targetUser.getUsername() == null) {
            return;
        }
        ConversationResponse payload = mapToConversationResponse(conversation, targetUser.getId());
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("type", eventType);
        event.put("conversation", payload);
        messagingTemplate.convertAndSend("/topic/user/" + targetUser.getUsername() + "/conversations", event);
    }

    private ConversationResponse mapToConversationResponse(ConversationEntity entity, Long userId) {
        List<ConversationMemberEntity> members = conversationMemberRepository.findByConversationId(entity.getId());
        List<ConversationMemberResponse> memberResponses = members.stream()
                .map(m -> ConversationMemberResponse.builder()
                        .id(m.getId())
                        .userId(m.getUser().getId())
                        .username(m.getUser().getUsername())
                        .firstName(m.getUser().getFirstName())
                        .lastName(m.getUser().getLastName())
                        .avatarUrl(m.getUser().getAvatarUrl())
                        .role(m.getRole())
                        .joinedAt(m.getJoinedAt())
                        .build())
                .toList();

        String resolvedName = entity.getName();
        String resolvedAvatarUrl = entity.getAvatarUrl();
        if (entity.getType() == ConversationType.PRIVATE && userId != null) {
            ConversationMemberResponse otherMember = memberResponses.stream()
                    .filter(m -> m.getUserId() != null && !m.getUserId().equals(userId))
                    .findFirst()
                    .orElse(null);
            if (otherMember != null) {
                String fullName = ((otherMember.getFirstName() != null ? otherMember.getFirstName() : "")
                        + " " + (otherMember.getLastName() != null ? otherMember.getLastName() : "")).trim();
                resolvedName = !fullName.isEmpty() ? fullName : otherMember.getUsername();
                if (otherMember.getAvatarUrl() != null && !otherMember.getAvatarUrl().isBlank()) {
                    resolvedAvatarUrl = otherMember.getAvatarUrl();
                }
            }
        }

        String lastMessage = null;
        Date lastMessageTime = null;
        Optional<MessageEntity> latestMsg = messageRepository
                .findFirstByConversationIdAndStatusOrderByCreatedAtDesc(entity.getId(), MessageStatus.SENT);
        if (latestMsg.isPresent()) {
            lastMessage = latestMsg.get().getContent();
            lastMessageTime = latestMsg.get().getCreatedAt();
        }

        Long unreadCount = 0L;
        if (userId != null) {
            unreadCount = messageStatusRepository.countUnreadMessages(entity.getId(), userId);
        }

        return ConversationResponse.builder()
                .id(entity.getId())
                .name(resolvedName)
                .avatarUrl(resolvedAvatarUrl)
                .description(entity.getDescription())
                .type(entity.getType())
                .status(entity.getStatus())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .lastMessage(lastMessage)
                .lastMessageTime(lastMessageTime)
                .unreadCount(unreadCount)
                .members(memberResponses)
                .build();
    }
}
