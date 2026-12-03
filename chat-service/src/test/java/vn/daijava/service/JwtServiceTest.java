package vn.daijava.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import vn.daijava.common.TokenType;
import vn.daijava.service.impl.JwtServiceImpl;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JWT Service Unit Tests")
class JwtServiceTest {

    private JwtServiceImpl jwtService;

    private static final String ACCESS_KEY = "sK/Lkxxd4RHYYm/6O1odrFYHejeBIFzBXKH6XrFovY4=";
    private static final String REFRESH_KEY = "Mdacrs7e8oDoSUW+CUVPSaoBdkcqnoqQN6plBD+4mbU=";

    @BeforeEach
    void setUp() {
        jwtService = new JwtServiceImpl();
        ReflectionTestUtils.setField(jwtService, "accessKey", ACCESS_KEY);
        ReflectionTestUtils.setField(jwtService, "refreshKey", REFRESH_KEY);
        ReflectionTestUtils.setField(jwtService, "expiryMinutes", 60L);
        ReflectionTestUtils.setField(jwtService, "expiryDay", 14L);
    }

    @Test
    @DisplayName("Should generate valid access token and extract username correctly")
    void testGenerateAndExtractAccessToken() {
        String username = "john_doe";
        List<String> roles = List.of("ROLE_USER");

        String token = jwtService.generateAccessToken(username, roles);

        assertNotNull(token);
        assertFalse(token.isBlank());

        String extractedUsername = jwtService.extractUsername(token, TokenType.ACCESS_TOKEN);
        assertEquals(username, extractedUsername);
    }

    @Test
    @DisplayName("Should generate valid refresh token and extract username correctly")
    void testGenerateAndExtractRefreshToken() {
        String username = "jane_doe";
        List<String> roles = List.of("ROLE_ADMIN");

        String token = jwtService.generateRefreshToken(username, roles);

        assertNotNull(token);
        assertFalse(token.isBlank());

        String extractedUsername = jwtService.extractUsername(token, TokenType.REFRESH_TOKEN);
        assertEquals(username, extractedUsername);
    }

    @Test
    @DisplayName("Should throw exception when verifying access token with refresh key type")
    void testCrossTokenKeyValidation() {
        String username = "alice";
        String accessToken = jwtService.generateAccessToken(username, List.of("ROLE_USER"));

        assertThrows(Exception.class, () -> jwtService.extractUsername(accessToken, TokenType.REFRESH_TOKEN));
    }
}

