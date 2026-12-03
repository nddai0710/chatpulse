package vn.daijava.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import vn.daijava.controller.request.UserCreationRequest;
import vn.daijava.controller.request.UserPasswordRequest;
import vn.daijava.controller.request.UserUpdateRequest;
import vn.daijava.controller.response.ApiResponse;
import vn.daijava.controller.response.UserResponse;
import vn.daijava.service.OnlineStatusService;
import vn.daijava.service.UserService;

@RestController
@RequestMapping("/user")
@Tag(name = "User Controller")
@RequiredArgsConstructor
@Slf4j(topic = "USER-CONTROLLER")
@Validated
public class UserController {

    private final UserService userService;
    private final OnlineStatusService onlineStatusService;

    @Operation(summary = "Get current user profile", description = "API retrieve profile of currently authenticated user")
    @GetMapping("/me")
    public ApiResponse getCurrentUserProfile(@AuthenticationPrincipal UserDetails userDetails) {
        log.info("Get current user profile: {}", userDetails.getUsername());
        UserResponse user = userService.findByUsername(userDetails.getUsername());
        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("Thông tin cá nhân")
                .data(user)
                .build();
    }

    @Operation(summary = "Get online users", description = "API retrieve list of currently connected online users")
    @GetMapping("/online")
    public ApiResponse getOnlineUsers() {
        log.info("Get online users request");
        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("Người dùng đang trực tuyến")
                .data(onlineStatusService.getOnlineUsers())
                .build();
    }

    @Operation(summary = "Search users", description = "API search users by keyword")
    @GetMapping("/search")
    public ApiResponse searchUsers(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        log.info("Search users with keyword: {}", keyword);
        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("Kết quả tìm kiếm người dùng")
                .data(userService.searchActiveUsers(keyword, page, size))
                .build();
    }

    @Operation(summary = "Get user list", description = "API retrieve users from database")
    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('Manager', 'Admin')")
    public ApiResponse getList(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        log.info("Get user list");

        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("Danh sách người dùng")
                .data(userService.findAll(keyword, sort, page, size))
                .build();
    }

    @Operation(summary = "Get user detail", description = "API retrieve user detail by ID from database")
    @GetMapping("/{userId}")
    public ApiResponse getUserDetail(@PathVariable @Min(value = 1, message = "userId must be equals or greater than 1") Long userId) {
        log.info("Get user detail by ID: {}", userId);
        UserResponse userDetail = userService.findById(userId);

        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("Chi tiết người dùng")
                .data(userDetail)
                .build();
    }

    @Operation(summary = "Create user", description = "API add new user to database")
    @PostMapping("/add")
    public ApiResponse createUser(@RequestBody @Valid UserCreationRequest request) {
        log.info("Create user: {}", request.getUsername());

        return ApiResponse.builder()
                .status(HttpStatus.CREATED.value())
                .message("Tạo người dùng thành công")
                .data(userService.save(request))
                .build();
    }

    @Operation(summary = "Update user", description = "API update user in database")
    @PutMapping("/upd")
    public ApiResponse updateUser(@RequestBody @Valid UserUpdateRequest request) {
        log.info("Updating user: {}", request.getId());
        userService.update(request);

        return ApiResponse.builder()
                .status(HttpStatus.ACCEPTED.value())
                .message("Cập nhật thông tin thành công")
                .build();
    }

    @Operation(summary = "Change password", description = "API change password for user")
    @PatchMapping("/change-pwd")
    public ApiResponse changePassword(@RequestBody @Valid UserPasswordRequest request) {
        log.info("Changing password: {}", request.getId());
        userService.changePassword(request);

        return ApiResponse.builder()
                .status(HttpStatus.NO_CONTENT.value())
                .message("Đổi mật khẩu thành công")
                .build();
    }

    @Operation(summary = "Delete user", description = "API deactivate user from database")
    @DeleteMapping("/del/{userId}")
    @PreAuthorize("hasAuthority('Admin')")
    public ApiResponse deleteUser(@PathVariable @Min(value = 1, message = "userId must be equals or greater than 1") Long userId) {
        log.info("Deleting user: {}", userId);
        userService.delelte(userId);

        return ApiResponse.builder()
                .status(HttpStatus.RESET_CONTENT.value())
                .message("Đã xóa người dùng")
                .build();
    }
}
