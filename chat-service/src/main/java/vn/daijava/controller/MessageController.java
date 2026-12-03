package vn.daijava.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vn.daijava.controller.request.MessageCreationRequest;
import vn.daijava.controller.request.MessageUpdateRequest;
import vn.daijava.controller.request.ReactionRequest;
import vn.daijava.controller.response.ApiResponse;
import vn.daijava.model.UserEntity;
import vn.daijava.repository.UserRepository;
import vn.daijava.service.MessageService;

@RestController
@RequestMapping("/message")
@Tag(name = "Message Controller")
@RequiredArgsConstructor
@Slf4j(topic = "MESSAGE-CONTROLLER")
@Validated
public class MessageController {

    private final MessageService messageService;
    private final UserRepository userRepository;

    @Operation(summary = "Get conversation messages", description = "API retrieve paginated message history for a conversation")
    @GetMapping("/list/{conversationId}")
    public ApiResponse getMessages(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable @Min(value = 1, message = "conversationId must be greater than 0") Long conversationId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {

        log.info("Get messages for conversation: {}", conversationId);
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());

        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("message list")
                .data(messageService.findMessagesByConversation(currentUser.getId(), conversationId, page, size))
                .build();
    }

    @Operation(summary = "Send message", description = "API send message to conversation via REST and broadcast to WebSocket")
    @PostMapping("/add")
    public ApiResponse sendMessage(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody @Valid MessageCreationRequest request) {

        log.info("Send message to conversation: {}", request.getConversationId());
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());

        return ApiResponse.builder()
                .status(HttpStatus.CREATED.value())
                .message("message sent successful")
                .data(messageService.save(currentUser.getId(), request))
                .build();
    }

    @Operation(summary = "Edit message", description = "API for sender to edit their sent message")
    @PutMapping("/{messageId}")
    public ApiResponse editMessage(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable @Min(value = 1, message = "messageId must be greater than 0") Long messageId,
            @RequestBody @Valid MessageUpdateRequest request) {

        log.info("Edit message {} by user {}", messageId, userDetails.getUsername());
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());

        return ApiResponse.builder()
                .status(HttpStatus.ACCEPTED.value())
                .message("message updated successfully")
                .data(messageService.editMessage(currentUser.getId(), messageId, request))
                .build();
    }

    @Operation(summary = "Delete message", description = "API soft delete message")
    @DeleteMapping("/del/{messageId}")
    public ApiResponse deleteMessage(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable @Min(value = 1, message = "messageId must be greater than 0") Long messageId) {

        log.info("Delete message: {}", messageId);
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());
        messageService.delete(currentUser.getId(), messageId);

        return ApiResponse.builder()
                .status(HttpStatus.RESET_CONTENT.value())
                .message("message deleted successfully")
                .build();
    }

    @Operation(summary = "Mark messages as read", description = "API mark all unread messages in conversation as read")
    @PatchMapping("/read/{conversationId}")
    public ApiResponse markAsRead(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable @Min(value = 1, message = "conversationId must be greater than 0") Long conversationId) {

        log.info("Marking messages as read for conversation: {} by user: {}", conversationId, userDetails.getUsername());
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());
        messageService.markAsRead(currentUser.getId(), conversationId);

        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("messages marked as read successfully")
                .build();
    }

    @Operation(summary = "Search messages in conversation", description = "API search messages by keyword within a conversation")
    @GetMapping("/search/{conversationId}")
    public ApiResponse searchMessages(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable @Min(value = 1, message = "conversationId must be greater than 0") Long conversationId,
            @RequestParam(required = false, defaultValue = "") String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size) {

        log.info("Search messages in conversation: {} with keyword: '{}'", conversationId, keyword);
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());

        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("messages search results")
                .data(messageService.searchMessages(currentUser.getId(), conversationId, keyword, page, size))
                .build();
    }

    @Operation(summary = "React to message", description = "API toggle emoji reaction on a message")
    @PostMapping("/{messageId}/reaction")
    public ApiResponse reactMessage(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable @Min(value = 1, message = "messageId must be greater than 0") Long messageId,
            @RequestBody @Valid ReactionRequest request) {

        log.info("User {} reacting to message {} with emoji: {}", userDetails.getUsername(), messageId, request.getEmoji());
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());

        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("reaction updated successfully")
                .data(messageService.reactMessage(currentUser.getId(), messageId, request.getEmoji()))
                .build();
    }

    @Operation(summary = "Toggle pin message", description = "API to pin or unpin a message")
    @PatchMapping("/{messageId}/pin")
    public ApiResponse togglePinMessage(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable @Min(value = 1, message = "messageId must be greater than 0") Long messageId) {

        log.info("Toggle pin message {} by user {}", messageId, userDetails.getUsername());
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());

        return ApiResponse.builder()
                .status(HttpStatus.ACCEPTED.value())
                .message("Message pin status updated successfully")
                .data(messageService.togglePinMessage(currentUser.getId(), messageId))
                .build();
    }

    @Operation(summary = "Get pinned messages", description = "API retrieve all pinned messages in conversation")
    @GetMapping("/pinned/{conversationId}")
    public ApiResponse getPinnedMessages(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable @Min(value = 1, message = "conversationId must be greater than 0") Long conversationId) {

        log.info("Get pinned messages in conversation {} by user {}", conversationId, userDetails.getUsername());
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());

        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("pinned messages")
                .data(messageService.findPinnedMessages(currentUser.getId(), conversationId))
                .build();
    }
}
