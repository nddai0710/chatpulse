package vn.daijava.service.impl;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import vn.daijava.common.MessageType;
import vn.daijava.controller.response.FileUploadResponse;
import vn.daijava.exception.InvalidDataException;
import vn.daijava.service.FileStorageService;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
@Slf4j(topic = "FILE-STORAGE-SERVICE")
public class FileStorageServiceImpl implements FileStorageService {

    private final Path uploadLocation = Paths.get("uploads").toAbsolutePath().normalize();

    @Value("${storage.cloudinary.cloud-name:}")
    private String cloudinaryCloudName = "";

    @Value("${storage.cloudinary.api-key:}")
    private String cloudinaryApiKey = "";

    @Value("${storage.cloudinary.api-secret:}")
    private String cloudinaryApiSecret = "";

    @Value("${storage.cloudinary.folder:chatpulse}")
    private String cloudinaryFolder = "chatpulse";

    public FileStorageServiceImpl() {
        try {
            Files.createDirectories(uploadLocation);
            log.info("Initialized upload directory at: {}", uploadLocation);
        } catch (IOException e) {
            log.error("Could not create upload directory", e);
            throw new RuntimeException("Could not initialize storage location", e);
        }
    }

    @Override
    public FileUploadResponse storeFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidDataException("Failed to store empty file");
        }

        String originalFilename = StringUtils.cleanPath(Objects.requireNonNullElse(file.getOriginalFilename(), "file"));

        // Security check against path traversal
        if (originalFilename.contains("..")) {
            throw new InvalidDataException("Cannot store file with relative path outside current directory: " + originalFilename);
        }

        String contentType = file.getContentType();
        MessageType messageType = (contentType != null && contentType.startsWith("image/"))
                ? MessageType.IMAGE
                : MessageType.FILE;

        if (isCloudinaryConfigured()) {
            return uploadToCloudinary(file, originalFilename, contentType, messageType);
        }

        String extension = "";
        int dotIndex = originalFilename.lastIndexOf('.');
        if (dotIndex > 0) {
            extension = originalFilename.substring(dotIndex);
        }

        String storedFileName = UUID.randomUUID() + extension;
        Path targetLocation = this.uploadLocation.resolve(storedFileName);

        try (InputStream inputStream = file.getInputStream()) {
            Files.copy(inputStream, targetLocation, StandardCopyOption.REPLACE_EXISTING);
            log.info("Successfully stored file locally: {} as {}", originalFilename, storedFileName);
        } catch (IOException e) {
            log.error("Failed to store file: {}", originalFilename, e);
            throw new RuntimeException("Failed to store file " + originalFilename, e);
        }

        return FileUploadResponse.builder()
                .originalFileName(originalFilename)
                .storedFileName(storedFileName)
                .fileUrl("/uploads/" + storedFileName)
                .contentType(contentType)
                .fileSize(file.getSize())
                .messageType(messageType)
                .build();
    }

    public boolean isCloudinaryConfigured() {
        return StringUtils.hasText(cloudinaryCloudName)
                && StringUtils.hasText(cloudinaryApiKey)
                && StringUtils.hasText(cloudinaryApiSecret);
    }

    public String generateCloudinarySignature(String folder, long timestamp, String apiSecret) {
        String payload = "folder=" + folder + "&timestamp=" + timestamp + apiSecret;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] hash = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 algorithm unavailable", e);
        }
    }

    private FileUploadResponse uploadToCloudinary(MultipartFile file, String originalFilename, String contentType, MessageType messageType) {
        String resourceType = messageType == MessageType.IMAGE ? "image" : "raw";
        String endpoint = String.format("https://api.cloudinary.com/v1_1/%s/%s/upload", cloudinaryCloudName.trim(), resourceType);
        long timestamp = Instant.now().getEpochSecond();
        String folder = StringUtils.hasText(cloudinaryFolder) ? cloudinaryFolder.trim() : "chatpulse";
        String signature = generateCloudinarySignature(folder, timestamp, cloudinaryApiSecret.trim());
        String boundary = "----ChatPulseBoundary" + UUID.randomUUID().toString().replace("-", "");

        try {
            byte[] multipartBody = buildMultipartBody(boundary, file, originalFilename, contentType, folder, timestamp, signature);

            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(15))
                    .build();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(multipartBody))
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 300) {
                log.error("Cloudinary upload failed ({}): {}", response.statusCode(), response.body());
                throw new RuntimeException("Cloudinary upload failed with status " + response.statusCode());
            }

            JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
            String secureUrl = json.has("secure_url") && !json.get("secure_url").isJsonNull()
                    ? json.get("secure_url").getAsString()
                    : null;
            if (!StringUtils.hasText(secureUrl)) {
                throw new RuntimeException("Cloudinary upload response missing secure_url");
            }
            String publicId = json.has("public_id") && !json.get("public_id").isJsonNull()
                    ? json.get("public_id").getAsString()
                    : originalFilename;

            log.info("Successfully uploaded file to Cloudinary: {} -> {}", originalFilename, publicId);
            return FileUploadResponse.builder()
                    .originalFileName(originalFilename)
                    .storedFileName(publicId)
                    .fileUrl(secureUrl)
                    .contentType(contentType)
                    .fileSize(file.getSize())
                    .messageType(messageType)
                    .build();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted while uploading file to Cloudinary", e);
        } catch (IOException e) {
            log.error("Failed to upload file {} to Cloudinary", originalFilename, e);
            throw new RuntimeException("Failed to upload file to Cloudinary: " + originalFilename, e);
        }
    }

    private byte[] buildMultipartBody(String boundary, MultipartFile file, String originalFilename,
                                      String contentType, String folder, long timestamp, String signature) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        writeFormField(out, boundary, "api_key", cloudinaryApiKey.trim());
        writeFormField(out, boundary, "timestamp", String.valueOf(timestamp));
        writeFormField(out, boundary, "folder", folder);
        writeFormField(out, boundary, "signature", signature);

        String resolvedContentType = StringUtils.hasText(contentType) ? contentType : "application/octet-stream";
        String safeFileName = originalFilename.replace("\"", "_");
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"file\"; filename=\"" + safeFileName + "\"\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Type: " + resolvedContentType + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(file.getBytes());
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
        out.write(("--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }

    private void writeFormField(ByteArrayOutputStream out, String boundary, String name, String value) throws IOException {
        out.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(value.getBytes(StandardCharsets.UTF_8));
        out.write("\r\n".getBytes(StandardCharsets.UTF_8));
    }
}
