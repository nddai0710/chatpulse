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
import vn.daijava.common.MemberRole;
import vn.daijava.controller.request.ConversationCreationRequest;
import vn.daijava.controller.request.ConversationUpdateRequest;
import vn.daijava.controller.response.ApiResponse;
import vn.daijava.model.UserEntity;
import vn.daijava.repository.UserRepository;
import vn.daijava.service.ConversationService;

@RestController
@RequestMapping("/conversation")
@Tag(name = "Conversation Controller")
@RequiredArgsConstructor
@Slf4j(topic = "CONVERSATION-CONTROLLER")
@Validated
public class ConversationController {

    private final ConversationService conversationService;
    private final UserRepository userRepository;

    @Operation(summary = "Get user conversations", description = "API retrieve conversations for current user")
    @GetMapping("/list")
    public ApiResponse getList(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        log.info("Get conversations for user: {}", userDetails.getUsername());
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());

        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("Danh sách cuộc trò chuyện")
                .data(conversationService.findUserConversations(currentUser.getId(), page, size))
                .build();
    }

    @Operation(summary = "Get conversation detail", description = "API retrieve conversation detail by ID")
    @GetMapping("/{conversationId}")
    public ApiResponse getDetail(
            @PathVariable @Min(value = 1, message = "conversationId must be greater than 0") Long conversationId) {

        log.info("Get conversation detail: {}", conversationId);

        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("Chi tiết cuộc trò chuyện")
                .data(conversationService.findById(conversationId))
                .build();
    }

    @Operation(summary = "Create conversation", description = "API create new 1-on-1 or group conversation")
    @PostMapping("/add")
    public ApiResponse createConversation(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody @Valid ConversationCreationRequest request) {

        log.info("Creating conversation by user: {}", userDetails.getUsername());
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());

        return ApiResponse.builder()
                .status(HttpStatus.CREATED.value())
                .message("Tạo cuộc trò chuyện thành công")
                .data(conversationService.save(currentUser.getId(), request))
                .build();
    }

    @Operation(summary = "Update conversation", description = "API update conversation name")
    @PutMapping("/upd")
    public ApiResponse updateConversation(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody @Valid ConversationUpdateRequest request) {

        log.info("Updating conversation: {}", request.getId());
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());
        conversationService.update(currentUser.getId(), request);

        return ApiResponse.builder()
                .status(HttpStatus.ACCEPTED.value())
                .message("Cập nhật cuộc trò chuyện thành công")
                .build();
    }

    @Operation(summary = "Delete conversation", description = "API deactivate conversation")
    @DeleteMapping("/del/{conversationId}")
    public ApiResponse deleteConversation(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable @Min(value = 1, message = "conversationId must be greater than 0") Long conversationId) {

        log.info("Deleting conversation: {}", conversationId);
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());
        conversationService.delete(currentUser.getId(), conversationId);

        return ApiResponse.builder()
                .status(HttpStatus.RESET_CONTENT.value())
                .message("Đã xóa cuộc trò chuyện")
                .build();
    }

    @Operation(summary = "Add member to conversation", description = "API add user to group conversation")
    @PostMapping("/{conversationId}/member/add")
    public ApiResponse addMember(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long conversationId,
            @RequestParam Long targetUserId) {

        log.info("Add user {} to conversation {}", targetUserId, conversationId);
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());
        conversationService.addMember(currentUser.getId(), conversationId, targetUserId);

        return ApiResponse.builder()
                .status(HttpStatus.ACCEPTED.value())
                .message("Đã thêm thành viên vào nhóm")
                .build();
    }

    @Operation(summary = "Remove member from conversation", description = "API remove user from conversation")
    @DeleteMapping("/{conversationId}/member/del/{targetUserId}")
    public ApiResponse removeMember(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long conversationId,
            @PathVariable Long targetUserId) {

        log.info("Remove user {} from conversation {}", targetUserId, conversationId);
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());
        conversationService.removeMember(currentUser.getId(), conversationId, targetUserId);

        return ApiResponse.builder()
                .status(HttpStatus.RESET_CONTENT.value())
                .message("Đã xóa thành viên khỏi nhóm")
                .build();
    }

    @Operation(summary = "Leave conversation", description = "API for current user to leave conversation")
    @PostMapping("/{conversationId}/leave")
    public ApiResponse leaveConversation(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long conversationId,
            @RequestParam(required = false) Long newOwnerId) {

        log.info("User {} leaves conversation {}", userDetails.getUsername(), conversationId);
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());
        conversationService.leave(currentUser.getId(), conversationId, newOwnerId);

        return ApiResponse.builder()
                .status(HttpStatus.ACCEPTED.value())
                .message("Đã rời khỏi cuộc trò chuyện")
                .build();
    }

    @Operation(summary = "Change member role", description = "API to change member role (OWNER only)")
    @PatchMapping("/{conversationId}/member/{targetUserId}/role")
    public ApiResponse changeMemberRole(
            @AuthenticationPrincipal UserDetails userDetails,
            @PathVariable Long conversationId,
            @PathVariable Long targetUserId,
            @RequestParam MemberRole role) {

        log.info("Change role of user {} to {} in conversation {}", targetUserId, role, conversationId);
        UserEntity currentUser = userRepository.findByUsername(userDetails.getUsername());
        conversationService.changeMemberRole(currentUser.getId(), conversationId, targetUserId, role);

        return ApiResponse.builder()
                .status(HttpStatus.ACCEPTED.value())
                .message("Cập nhật vai trò thành công")
                .build();
    }
}
