package vn.daijava.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import vn.daijava.exception.InvalidDataException;
import vn.daijava.service.EmailService;

import javax.naming.Context;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import javax.naming.directory.InitialDirContext;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Service
@Slf4j(topic = "EMAIL-SERVICE")
public class EmailServiceImpl implements EmailService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(?:\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$"
    );

    private static final Set<String> DISPOSABLE_DOMAINS = Set.of(
            "mailinator.com",
            "tempmail.com",
            "temp-mail.org",
            "temp-mail.io",
            "10minutemail.com",
            "10minutemail.net",
            "guerrillamail.com",
            "guerrillamail.org",
            "guerrillamailblock.com",
            "sharklasers.com",
            "yopmail.com",
            "yopmail.fr",
            "trashmail.com",
            "trashmail.net",
            "getnada.com",
            "dispostable.com",
            "maildrop.cc",
            "throwawaymail.com",
            "fakeinbox.com",
            "mintemail.com",
            "mohmal.com",
            "emailondeck.com",
            "burnermail.io",
            "mailnesia.com",
            "spamgourmet.com",
            "tempmailo.com",
            "incognitomail.org",
            "example.com",
            "example.org",
            "example.net",
            "test.com",
            "invalid.com",
            "localhost"
    );

    @Value("${app.email.provider:auto}")
    private String provider = "auto";

    @Value("${app.email.from-address:no-reply@chatpulse.app}")
    private String fromAddress = "no-reply@chatpulse.app";

    @Value("${app.email.from-name:ChatPulse}")
    private String fromName = "ChatPulse";

    @Value("${app.email.brevo-api-key:}")
    private String brevoApiKey = "";

    @Value("${app.email.resend-api-key:}")
    private String resendApiKey = "";

    @Value("${app.email.check-mx:true}")
    private boolean checkMx = true;

    @Value("${app.email.otp-expiry-minutes:10}")
    private int otpExpiryMinutes = 10;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Override
    public String validateRealEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new InvalidDataException("Vui lòng nhập địa chỉ email thật để đăng ký.");
        }

        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new InvalidDataException("Định dạng email không hợp lệ.");
        }

        int atIndex = normalized.indexOf('@');
        String domain = normalized.substring(atIndex + 1);
        if (isDisposableOrBlockedDomain(domain)) {
            throw new InvalidDataException("Không chấp nhận email tạm thời hoặc email ảo. Vui lòng sử dụng email thật.");
        }

        if (checkMx) {
            verifyDomainHasMxRecord(domain);
        }

        return normalized;
    }

    @Override
    public void sendVerificationOtp(String toEmail, String displayName, String otpCode) {
        String safeName = (displayName == null || displayName.isBlank()) ? toEmail : displayName.trim();
        String subject = "Mã xác thực tài khoản ChatPulse";
        String htmlContent = buildVerificationHtml(safeName, otpCode);
        String resolvedProvider = resolveProvider();

        if ("brevo".equals(resolvedProvider)) {
            sendViaBrevo(toEmail, safeName, subject, htmlContent);
            return;
        }
        if ("resend".equals(resolvedProvider)) {
            sendViaResend(toEmail, subject, htmlContent);
            return;
        }

        log.warn("Email API key is not configured (provider={}). Verification OTP for {} is {}", resolvedProvider, toEmail, otpCode);
    }

    private boolean isDisposableOrBlockedDomain(String domain) {
        return DISPOSABLE_DOMAINS.stream()
                .anyMatch(blocked -> domain.equals(blocked) || domain.endsWith("." + blocked));
    }

    private void verifyDomainHasMxRecord(String domain) {
        DirContext context = null;
        try {
            Hashtable<String, String> env = new Hashtable<>();
            env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.dns.DnsContextFactory");
            env.put(Context.PROVIDER_URL, "dns:");
            env.put("com.sun.jndi.dns.timeout.initial", "3000");
            env.put("com.sun.jndi.dns.timeout.retries", "1");

            context = new InitialDirContext(env);
            Attributes attrs = context.getAttributes(domain, new String[]{"MX"});
            Attribute mx = attrs != null ? attrs.get("MX") : null;
            if (mx == null || mx.size() == 0) {
                throw new InvalidDataException("Tên miền email không có máy chủ nhận thư (MX). Vui lòng kiểm tra lại email.");
            }
        } catch (InvalidDataException ex) {
            throw ex;
        } catch (NamingException ex) {
            log.warn("DNS MX lookup failed for domain {}: {}", domain, ex.getMessage());
            throw new InvalidDataException("Tên miền email không tồn tại hoặc không thể nhận thư. Vui lòng dùng email thật.");
        } finally {
            if (context != null) {
                try {
                    context.close();
                } catch (NamingException ignored) {
                    // Ignore close error
                }
            }
        }
    }

    private String resolveProvider() {
        String configured = provider == null ? "auto" : provider.trim().toLowerCase(Locale.ROOT);
        if ("brevo".equals(configured)) {
            if (brevoApiKey == null || brevoApiKey.isBlank()) {
                throw new InvalidDataException("Hệ thống chưa cấu hình BREVO_API_KEY để gửi email xác thực.");
            }
            return "brevo";
        }
        if ("resend".equals(configured)) {
            if (resendApiKey == null || resendApiKey.isBlank()) {
                throw new InvalidDataException("Hệ thống chưa cấu hình RESEND_API_KEY để gửi email xác thực.");
            }
            return "resend";
        }
        if (brevoApiKey != null && !brevoApiKey.isBlank()) {
            return "brevo";
        }
        if (resendApiKey != null && !resendApiKey.isBlank()) {
            return "resend";
        }
        return "log";
    }

    private void sendViaBrevo(String toEmail, String displayName, String subject, String htmlContent) {
        Map<String, Object> payload = Map.of(
                "sender", Map.of("name", fromName, "email", fromAddress),
                "to", List.of(Map.of("email", toEmail, "name", displayName)),
                "subject", subject,
                "htmlContent", htmlContent
        );

        postJson(
                "https://api.brevo.com/v3/smtp/email",
                Map.of("api-key", brevoApiKey.trim()),
                payload,
                "Brevo"
        );
    }

    private void sendViaResend(String toEmail, String subject, String htmlContent) {
        String formattedFrom = String.format("%s <%s>", fromName, fromAddress);
        Map<String, Object> payload = Map.of(
                "from", formattedFrom,
                "to", List.of(toEmail),
                "subject", subject,
                "html", htmlContent
        );

        postJson(
                "https://api.resend.com/emails",
                Map.of("Authorization", "Bearer " + resendApiKey.trim()),
                payload,
                "Resend"
        );
    }

    private void postJson(String endpoint, Map<String, String> headers, Map<String, Object> payload, String providerName) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            HttpRequest.Builder builder = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));

            headers.forEach(builder::header);
            HttpResponse<String> response = httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            if (response.statusCode() >= 400) {
                log.error("{} email API returned {}: {}", providerName, response.statusCode(), response.body());
                throw new InvalidDataException("Không thể gửi email xác thực lúc này. Vui lòng kiểm tra lại địa chỉ email hoặc thử lại sau.");
            }
            log.info("Sent verification email via {} to {} (status={})", providerName, payload.get("to"), response.statusCode());
        } catch (InvalidDataException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new InvalidDataException("Quá trình gửi email xác thực bị gián đoạn. Vui lòng thử lại.");
        } catch (IOException ex) {
            log.error("Failed to call {} API: {}", providerName, ex.getMessage());
            throw new InvalidDataException("Không thể kết nối máy chủ gửi email xác thực. Vui lòng thử lại sau.");
        }
    }

    private String buildVerificationHtml(String safeName, String otpCode) {
        String escapedName = safeName
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");

        return """
                <div style="font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; max-width: 520px; margin: 0 auto; padding: 28px 24px; background: #FAF7F2; color: #1C1917; border-radius: 16px; border: 1px solid #E7E5E4;">
                  <div style="font-size: 20px; font-weight: 700; color: #FF5A36; margin-bottom: 12px;">ChatPulse</div>
                  <p style="margin: 0 0 12px; font-size: 15px;">Xin chào <strong>%s</strong>,</p>
                  <p style="margin: 0 0 18px; font-size: 14px; line-height: 1.6; color: #57534E;">
                    Nhập mã OTP gồm 6 chữ số dưới đây để xác thực địa chỉ email và kích hoạt tài khoản ChatPulse của bạn:
                  </p>
                  <div style="background: #FFFFFF; border: 1px solid #E7E5E4; border-radius: 12px; padding: 18px; text-align: center; margin-bottom: 18px;">
                    <span style="font-size: 30px; font-weight: 700; letter-spacing: 8px; color: #1C1917;">%s</span>
                  </div>
                  <p style="margin: 0; font-size: 13px; color: #78716C;">
                    Mã có hiệu lực trong %d phút. Nếu bạn không yêu cầu đăng ký tài khoản, vui lòng bỏ qua email này.
                  </p>
                </div>
                """.formatted(escapedName, otpCode, otpExpiryMinutes);
    }
}
