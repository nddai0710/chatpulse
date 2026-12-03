package vn.daijava.service;

public interface EmailService {

    /**
     * Validates format, blocks disposable/fake domains, and checks DNS MX records when enabled.
     *
     * @param email raw email address
     * @return normalized lowercase email address
     */
    String validateRealEmail(String email);

    /**
     * Sends a 6-digit verification OTP to the given email address using the configured provider.
     *
     * @param toEmail     recipient email
     * @param displayName recipient display name
     * @param otpCode     6-digit OTP code
     */
    void sendVerificationOtp(String toEmail, String displayName, String otpCode);
}
