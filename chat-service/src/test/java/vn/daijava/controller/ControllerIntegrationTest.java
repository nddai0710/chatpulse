package vn.daijava.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import vn.daijava.common.MessageStatus;
import vn.daijava.common.MessageType;
import vn.daijava.common.TokenType;
import vn.daijava.common.UserStatus;
import vn.daijava.config.AppConfig;
import vn.daijava.config.CustomizeRequestFilter;
import vn.daijava.controller.response.FileUploadResponse;
import vn.daijava.controller.response.MessagePageResponse;
import vn.daijava.controller.response.MessageResponse;
import vn.daijava.controller.response.SignInRequest;
import vn.daijava.controller.response.TokenResponse;
import vn.daijava.exception.GlobalException;
import vn.daijava.model.Role;
import vn.daijava.model.UserEntity;
import vn.daijava.model.UserHasRole;
import vn.daijava.repository.UserRepository;
import vn.daijava.service.AuthenticationService;
import vn.daijava.service.FileStorageService;
import vn.daijava.service.JwtService;
import vn.daijava.service.MessageService;
import vn.daijava.service.UserService;
import vn.daijava.service.UserServiceDetail;

import java.util.Date;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {AuthenticationController.class, MessageController.class, UploadController.class})
@Import({AppConfig.class, CustomizeRequestFilter.class, GlobalException.class, UserServiceDetail.class})
@DisplayName("Controller & Security Integration Tests")
class ControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthenticationService authenticationService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private FileStorageService fileStorageService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private JwtService jwtService;

    private UserEntity testUser;

    @BeforeEach
    void setUp() {
        Role userRole = new Role();
        userRole.setId(2);
        userRole.setName("User");

        testUser = new UserEntity();
        testUser.setId(2L);
        testUser.setUsername("john_doe");
        testUser.setPassword("encoded");
        testUser.setStatus(UserStatus.ACTIVE);

        UserHasRole userHasRole = UserHasRole.builder()
                .user(testUser)
                .role(userRole)
                .build();
        testUser.setRoles(Set.of(userHasRole));

        when(jwtService.extractUsername("valid-token", TokenType.ACCESS_TOKEN)).thenReturn("john_doe");
        when(userRepository.findByUsername("john_doe")).thenReturn(testUser);
    }

    @Test
    @DisplayName("Should permit CORS preflight OPTIONS request from Vercel origin")
    void testCorsPreflightOptions() throws Exception {
        mockMvc.perform(options("/message/list/1")
                        .header("Origin", "https://chatpulse.vercel.app")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization, Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().exists("Access-Control-Allow-Origin"));
    }

    @Test
    @DisplayName("Should return 401 Unauthorized when accessing protected endpoint without token")
    void testUnauthenticatedMessageListReturns401() throws Exception {
        mockMvc.perform(get("/message/list/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("Should authenticate and return access & refresh tokens")
    void testAccessTokenEndpoint() throws Exception {
        when(authenticationService.getAccessToken(any(SignInRequest.class)))
                .thenReturn(TokenResponse.builder()
                        .accessToken("access-123")
                        .refreshToken("refresh-456")
                        .build());

        mockMvc.perform(post("/auth/access-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"john_doe\",\"password\":\"user123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-123"))
                .andExpect(jsonPath("$.refreshToken").value("refresh-456"));
    }

    @Test
    @DisplayName("Should refresh token and return new tokens")
    void testRefreshTokenEndpoint() throws Exception {
        when(authenticationService.getRefreshToken(any(String.class)))
                .thenReturn(TokenResponse.builder()
                        .accessToken("new-access-789")
                        .refreshToken("new-refresh-012")
                        .build());

        mockMvc.perform(post("/auth/refresh-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"refresh-456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("new-access-789"))
                .andExpect(jsonPath("$.refreshToken").value("new-refresh-012"));
    }

    @Test
    @DisplayName("Should return paginated messages when authenticated with valid JWT")
    void testAuthenticatedGetMessages() throws Exception {
        MessageResponse msg = MessageResponse.builder()
                .id(101L)
                .conversationId(1L)
                .senderId(2L)
                .senderUsername("john_doe")
                .content("Hello Cloud")
                .type(MessageType.TEXT)
                .status(MessageStatus.SENT)
                .createdAt(new Date())
                .build();

        MessagePageResponse pageResponse = new MessagePageResponse();
        pageResponse.setPageNumber(1);
        pageResponse.setPageSize(30);
        pageResponse.setTotalPages(2);
        pageResponse.setTotalElements(35);
        pageResponse.setMessages(List.of(msg));

        when(messageService.findMessagesByConversation(2L, 1L, 1, 30)).thenReturn(pageResponse);

        mockMvc.perform(get("/message/list/1")
                        .param("page", "1")
                        .param("size", "30")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.messages[0].content").value("Hello Cloud"));
    }

    @Test
    @DisplayName("Should return validation error payload when editing message with blank content")
    void testEditMessageValidationFailure() throws Exception {
        mockMvc.perform(put("/message/100")
                        .header("Authorization", "Bearer valid-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Dữ liệu không hợp lệ"));
    }

    @Test
    @DisplayName("Should register user with email verification flow")
    void testSignUpEndpointReturnsVerificationRequired() throws Exception {
        when(userService.registerWithEmailVerification(any()))
                .thenReturn(java.util.Map.of(
                        "userId", 10L,
                        "username", "an_nguyen",
                        "email", "an@gmail.com",
                        "verificationRequired", true
                ));

        mockMvc.perform(post("/auth/sign-up")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "An",
                                  "lastName": "Nguyen",
                                  "username": "an_nguyen",
                                  "email": "an@gmail.com",
                                  "phone": "0987654321",
                                  "password": "user123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.verificationRequired").value(true))
                .andExpect(jsonPath("$.data.email").value("an@gmail.com"));
    }

    @Test
    @DisplayName("Should verify email OTP and return 200")
    void testVerifyEmailEndpointSuccess() throws Exception {
        mockMvc.perform(post("/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"an@gmail.com\",\"code\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data").value(true));
    }

    @Test
    @DisplayName("Should reject resend verification when email is blank")
    void testResendVerificationValidationFailure() throws Exception {
        mockMvc.perform(post("/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Dữ liệu không hợp lệ"));
    }

    @Test
    @DisplayName("Should toggle pin status when authenticated")
    void testTogglePinMessage() throws Exception {
        MessageResponse pinned = MessageResponse.builder()
                .id(100L)
                .conversationId(1L)
                .isPinned(true)
                .pinnedBy(2L)
                .pinnedByUsername("john_doe")
                .build();

        when(messageService.togglePinMessage(2L, 100L)).thenReturn(pinned);

        mockMvc.perform(patch("/message/100/pin")
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isPinned").value(true))
                .andExpect(jsonPath("$.data.pinnedByUsername").value("john_doe"));
    }

    @Test
    @DisplayName("Should upload multipart image file when authenticated")
    void testUploadFileEndpoint() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "avatar.png",
                MediaType.IMAGE_PNG_VALUE,
                "fake-png-bytes".getBytes()
        );

        FileUploadResponse uploadResponse = FileUploadResponse.builder()
                .originalFileName("avatar.png")
                .storedFileName("uuid-avatar.png")
                .fileUrl("/uploads/uuid-avatar.png")
                .contentType(MediaType.IMAGE_PNG_VALUE)
                .fileSize(file.getSize())
                .messageType(MessageType.IMAGE)
                .build();

        when(fileStorageService.storeFile(any())).thenReturn(uploadResponse);

        mockMvc.perform(multipart("/upload")
                        .file(file)
                        .header("Authorization", "Bearer valid-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.fileUrl").value("/uploads/uuid-avatar.png"))
                .andExpect(jsonPath("$.data.messageType").value("IMAGE"));
    }
}
