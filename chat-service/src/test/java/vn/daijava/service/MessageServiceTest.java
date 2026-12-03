package vn.daijava.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import vn.daijava.common.ConversationStatus;
import vn.daijava.common.ConversationType;
import vn.daijava.common.MemberRole;
import vn.daijava.common.MessageStatus;
import vn.daijava.common.MessageType;
import vn.daijava.controller.request.MessageUpdateRequest;
import vn.daijava.controller.response.MessageResponse;
import vn.daijava.exception.InvalidDataException;
import vn.daijava.exception.ResourceNotFoundException;
import vn.daijava.model.ConversationEntity;
import vn.daijava.model.ConversationMemberEntity;
import vn.daijava.model.MessageEntity;
import vn.daijava.model.UserEntity;
import vn.daijava.repository.*;
import vn.daijava.service.impl.MessageServiceImpl;

import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Message Service Unit Tests")
class MessageServiceTest {

    @Mock
    private MessageRepository messageRepository;
    @Mock
    private MessageStatusRepository messageStatusRepository;
    @Mock
    private MessageReactionRepository messageReactionRepository;
    @Mock
    private ConversationRepository conversationRepository;
    @Mock
    private ConversationMemberRepository conversationMemberRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @InjectMocks
    private MessageServiceImpl messageService;

    private UserEntity userJohn;
    private UserEntity userJane;
    private ConversationEntity groupConversation;
    private ConversationEntity privateConversation;
    private MessageEntity textMessage;

    @BeforeEach
    void setUp() {
        userJohn = new UserEntity();
        userJohn.setId(1L);
        userJohn.setUsername("john_doe");
        userJohn.setFirstName("John");
        userJohn.setLastName("Doe");

        userJane = new UserEntity();
        userJane.setId(2L);
        userJane.setUsername("jane_doe");
        userJane.setFirstName("Jane");
        userJane.setLastName("Doe");

        groupConversation = new ConversationEntity();
        groupConversation.setId(10L);
        groupConversation.setName("Project Alpha");
        groupConversation.setType(ConversationType.GROUP);
        groupConversation.setStatus(ConversationStatus.ACTIVE);

        privateConversation = new ConversationEntity();
        privateConversation.setId(20L);
        privateConversation.setName("Direct Chat");
        privateConversation.setType(ConversationType.PRIVATE);
        privateConversation.setStatus(ConversationStatus.ACTIVE);

        textMessage = new MessageEntity();
        textMessage.setId(100L);
        textMessage.setSender(userJohn);
        textMessage.setConversation(groupConversation);
        textMessage.setContent("Initial message content");
        textMessage.setType(MessageType.TEXT);
        textMessage.setStatus(MessageStatus.SENT);
        textMessage.setIsEdited(false);
        textMessage.setIsPinned(false);
        textMessage.setCreatedAt(new Date());
    }

    @Test
    @DisplayName("Should successfully edit message when current user is the original sender")
    void testEditMessageSuccess() {
        when(messageRepository.findById(100L)).thenReturn(Optional.of(textMessage));
        when(messageRepository.save(any(MessageEntity.class))).thenAnswer(i -> i.getArgument(0));

        MessageUpdateRequest request = new MessageUpdateRequest();
        request.setContent("Updated message content");

        MessageResponse response = messageService.editMessage(1L, 100L, request);

        assertNotNull(response);
        assertEquals("Updated message content", response.getContent());
        assertTrue(response.getIsEdited());
        assertNotNull(response.getUpdatedAt());
        verify(messageRepository, times(1)).save(textMessage);
        verify(messagingTemplate, times(1)).convertAndSend(eq("/topic/conversation/10"), any(Object.class));
    }

    @Test
    @DisplayName("Should reject edit message when user is NOT the original sender")
    void testEditMessageUnauthorizedSender() {
        when(messageRepository.findById(100L)).thenReturn(Optional.of(textMessage));

        MessageUpdateRequest request = new MessageUpdateRequest();
        request.setContent("Hacked content");

        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> messageService.editMessage(2L, 100L, request));

        assertTrue(ex.getMessage().contains("Bạn chỉ có thể chỉnh sửa tin nhắn của chính mình"));
        verify(messageRepository, never()).save(any());
    }

    @Test
    @DisplayName("Should toggle pin message in GROUP conversation when user is ADMIN")
    void testTogglePinMessageInGroupAsAdmin() {
        when(messageRepository.findById(100L)).thenReturn(Optional.of(textMessage));
        when(userRepository.findById(2L)).thenReturn(Optional.of(userJane));

        ConversationMemberEntity adminMembership = new ConversationMemberEntity();
        adminMembership.setConversation(groupConversation);
        adminMembership.setUser(userJane);
        adminMembership.setRole(MemberRole.ADMIN);

        when(conversationMemberRepository.findByConversationIdAndUserId(10L, 2L))
                .thenReturn(Optional.of(adminMembership));
        when(messageRepository.save(any(MessageEntity.class))).thenAnswer(i -> i.getArgument(0));

        MessageResponse response = messageService.togglePinMessage(2L, 100L);

        assertNotNull(response);
        assertTrue(response.getIsPinned());
        assertEquals(2L, response.getPinnedBy());
        assertEquals("jane_doe", response.getPinnedByUsername());
        verify(messageRepository, times(1)).save(textMessage);
    }

    @Test
    @DisplayName("Should reject toggle pin in GROUP conversation when user is regular MEMBER")
    void testTogglePinMessageInGroupAsMemberRejected() {
        when(messageRepository.findById(100L)).thenReturn(Optional.of(textMessage));

        ConversationMemberEntity memberMembership = new ConversationMemberEntity();
        memberMembership.setConversation(groupConversation);
        memberMembership.setUser(userJane);
        memberMembership.setRole(MemberRole.MEMBER);

        when(conversationMemberRepository.findByConversationIdAndUserId(10L, 2L))
                .thenReturn(Optional.of(memberMembership));

        AccessDeniedException ex = assertThrows(AccessDeniedException.class,
                () -> messageService.togglePinMessage(2L, 100L));

        assertTrue(ex.getMessage().contains("Chỉ trưởng nhóm hoặc quản trị viên mới có thể ghim tin nhắn"));
        verify(messageRepository, never()).save(any());
    }
}
