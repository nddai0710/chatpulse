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

    @Operation(summary = "Sign up", description = "Public user registration endpoint")
    @PostMapping("/sign-up")
    public ApiResponse signUp(@RequestBody @Valid UserCreationRequest request) {
        log.info("Public registration request received for username: {}", request.getUsername());
        long userId = userService.save(request);
        return ApiResponse.builder()
                .status(HttpStatus.CREATED.value())
                .message("User registered successfully")
                .data(userId)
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
