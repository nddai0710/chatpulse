package vn.daijava.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import vn.daijava.exception.InvalidDataException;
import vn.daijava.service.impl.EmailServiceImpl;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Email Service Validation Tests")
class EmailServiceTest {

    private EmailServiceImpl emailService;

    @BeforeEach
    void setUp() {
        emailService = new EmailServiceImpl();
        ReflectionTestUtils.setField(emailService, "checkMx", false);
        ReflectionTestUtils.setField(emailService, "provider", "auto");
        ReflectionTestUtils.setField(emailService, "brevoApiKey", "");
        ReflectionTestUtils.setField(emailService, "resendApiKey", "");
    }

    @Test
    @DisplayName("Should normalize valid real email to trimmed lowercase")
    void testValidateRealEmailNormalizesValidAddress() {
        String normalized = emailService.validateRealEmail("  Nguyen.An@Gmail.com  ");
        assertEquals("nguyen.an@gmail.com", normalized);
    }

    @Test
    @DisplayName("Should reject blank or malformed email addresses")
    void testValidateRealEmailRejectsMalformed() {
        assertThrows(InvalidDataException.class, () -> emailService.validateRealEmail(" "));
        assertThrows(InvalidDataException.class, () -> emailService.validateRealEmail("not-an-email"));
        assertThrows(InvalidDataException.class, () -> emailService.validateRealEmail("user@domain"));
    }

    @Test
    @DisplayName("Should reject disposable and placeholder email domains")
    void testValidateRealEmailRejectsDisposableDomains() {
        assertThrows(InvalidDataException.class, () -> emailService.validateRealEmail("fake@mailinator.com"));
        assertThrows(InvalidDataException.class, () -> emailService.validateRealEmail("temp@10minutemail.com"));
        assertThrows(InvalidDataException.class, () -> emailService.validateRealEmail("sub@sub.yopmail.com"));
        assertThrows(InvalidDataException.class, () -> emailService.validateRealEmail("demo@example.com"));
    }

    @Test
    @DisplayName("Should fall back cleanly when no cloud email API key is configured in auto mode")
    void testSendVerificationOtpFallbackWithoutKey() {
        assertDoesNotThrow(() -> emailService.sendVerificationOtp("nguyen.an@gmail.com", "An Nguyen", "654321"));
    }

    @Test
    @DisplayName("Should fail if provider is forced to brevo without an API key")
    void testSendVerificationOtpFailsWhenForcedProviderMissingKey() {
        ReflectionTestUtils.setField(emailService, "provider", "brevo");
        assertThrows(InvalidDataException.class,
                () -> emailService.sendVerificationOtp("nguyen.an@gmail.com", "An Nguyen", "654321"));
    }
}
