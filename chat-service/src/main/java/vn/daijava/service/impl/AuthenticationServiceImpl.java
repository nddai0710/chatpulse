package vn.daijava.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import vn.daijava.common.TokenType;
import vn.daijava.common.UserStatus;
import vn.daijava.controller.response.SignInRequest;
import vn.daijava.controller.response.TokenResponse;
import vn.daijava.exception.InvalidDataException;
import vn.daijava.model.UserEntity;
import vn.daijava.repository.UserRepository;
import vn.daijava.service.AuthenticationService;
import vn.daijava.service.JwtService;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j(topic = "AUTHENTICATION-SERVICE")
public class AuthenticationServiceImpl implements AuthenticationService {

    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    @Override
    public TokenResponse getAccessToken(SignInRequest request) {
        log.info("get access token");

        List<String> authorities = new ArrayList<>();
        try {
            Authentication authenticate = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword()));
            log.info("authenticated user: {}", authenticate.isAuthenticated());

            authorities = authenticate.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .toList();
            log.info("authenticated roles: {}", authorities);

            SecurityContextHolder.getContext().setAuthentication(authenticate);
        } catch (DisabledException e) {
            log.warn("Disabled account login attempt for username: {}", request.getUsername());
            UserEntity user = userRepository.findByUsername(request.getUsername());
            if (user != null && user.getStatus() == UserStatus.NONE && !Boolean.TRUE.equals(user.getEmailVerified())) {
                throw new AccessDeniedException("Tài khoản chưa xác thực email. Vui lòng kiểm tra hộp thư để nhập mã OTP.");
            }
            throw new AccessDeniedException("Tài khoản đang tạm khóa hoặc chưa được kích hoạt.");
        } catch (AuthenticationException e) {
            log.error("Login fail, message = {}", e.getMessage());
            throw new AccessDeniedException("Tên đăng nhập hoặc mật khẩu không đúng.");
        }

        String accessToken = jwtService.generateAccessToken(request.getUsername(), authorities);
        String refreshToken = jwtService.generateRefreshToken(request.getUsername(), authorities);

        return TokenResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .build();
    }

    @Override
    public TokenResponse getRefreshToken(String refreshToken) {
        log.info("Process refresh token request");

        if (refreshToken == null || refreshToken.isBlank()) {
            throw new InvalidDataException("Refresh token không được để trống");
        }

        String token = refreshToken.trim();
        if (token.startsWith("{") && token.contains("refreshToken")) {
            try {
                JsonObject json = JsonParser.parseString(token).getAsJsonObject();
                if (json.has("refreshToken")) {
                    token = json.get("refreshToken").getAsString();
                }
            } catch (Exception ignored) {
            }
        }
        token = token.replace("\"", "").trim();

        String username = jwtService.extractUsername(token, TokenType.REFRESH_TOKEN);
        UserEntity user = userRepository.findByUsername(username);
        if (user == null || !user.isEnabled()) {
            throw new AccessDeniedException("Tài khoản không tồn tại hoặc chưa được kích hoạt");
        }

        List<String> authorities = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        String newAccessToken = jwtService.generateAccessToken(username, authorities);
        String newRefreshToken = jwtService.generateRefreshToken(username, authorities);

        return TokenResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .build();
    }
}
