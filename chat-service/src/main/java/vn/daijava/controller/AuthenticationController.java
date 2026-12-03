package vn.daijava.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import vn.daijava.controller.request.UserCreationRequest;
import vn.daijava.controller.response.ApiResponse;
import vn.daijava.controller.response.SignInRequest;
import vn.daijava.controller.response.TokenResponse;
import vn.daijava.service.AuthenticationService;
import vn.daijava.service.UserService;

@RestController
@RequestMapping("/auth")
@Slf4j(topic = "AUTHENTICATION-CONTROLLER")
@Tag(name = "Authentication Controller")
@RequiredArgsConstructor
public class AuthenticationController {

    private final AuthenticationService authenticationService;
    private final UserService userService;

    @Operation(summary = "Sign up", description = "Public user registration endpoint with email verification")
    @PostMapping("/sign-up")
    public ApiResponse signUp(@RequestBody @Valid UserCreationRequest request) {
        log.info("Public registration request received for username: {}", request.getUsername());
        return ApiResponse.builder()
                .status(HttpStatus.CREATED.value())
                .message("Mã xác thực đã được gửi tới email của bạn. Vui lòng kiểm tra hộp thư để kích hoạt tài khoản.")
                .data(userService.registerWithEmailVerification(request))
                .build();
    }

    @Operation(summary = "Verify email", description = "Verify email OTP code and activate user account")
    @PostMapping("/verify-email")
    public ApiResponse verifyEmail(@RequestBody @Valid vn.daijava.controller.request.VerifyEmailRequest request) {
        log.info("Email verification request received for email: {}", request.getEmail());
        userService.verifyEmail(request);
        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("Xác thực email thành công! Bạn có thể đăng nhập ngay bây giờ.")
                .data(true)
                .build();
    }

    @Operation(summary = "Resend verification code", description = "Resend 6-digit email verification OTP")
    @PostMapping("/resend-verification")
    public ApiResponse resendVerification(@RequestBody @Valid vn.daijava.controller.request.ResendVerificationRequest request) {
        log.info("Resend verification request received for email: {}", request.getEmail());
        userService.resendVerificationCode(request);
        return ApiResponse.builder()
                .status(HttpStatus.OK.value())
                .message("Đã gửi lại mã xác thực tới email của bạn.")
                .data(true)
                .build();
    }

    @Operation(summary = "Access token", description = "Get access token and refresh token by username and password")
    @PostMapping("/access-token")
    public TokenResponse getAccessToken(@RequestBody SignInRequest request) {
        log.info("Access token request received");
        return authenticationService.getAccessToken(request);
    }

    @Operation(summary = "Refresh token", description = "Get new access token by refresh token")
    @PostMapping("/refresh-token")
    public TokenResponse getRefreshToken(@RequestBody String refreshToken) {
        log.info("Refresh token request received");
        return authenticationService.getRefreshToken(refreshToken);
    }
}
