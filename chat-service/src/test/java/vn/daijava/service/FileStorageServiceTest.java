package vn.daijava.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import vn.daijava.common.MessageType;
import vn.daijava.controller.response.FileUploadResponse;
import vn.daijava.exception.InvalidDataException;
import vn.daijava.service.impl.FileStorageServiceImpl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("File Storage Service Tests")
class FileStorageServiceTest {

    private FileStorageServiceImpl fileStorageService;
    private final List<Path> createdFiles = new ArrayList<>();

    @BeforeEach
    void setUp() {
        fileStorageService = new FileStorageServiceImpl();
    }

    @AfterEach
    void tearDown() throws IOException {
        for (Path path : createdFiles) {
            Files.deleteIfExists(path);
        }
        createdFiles.clear();
    }

    @Test
    @DisplayName("Should store PNG image locally when Cloudinary is not configured")
    void testStoreImageLocally() {
        MockMultipartFile imageFile = new MockMultipartFile(
                "file",
                "photo.png",
                MediaType.IMAGE_PNG_VALUE,
                "png-content".getBytes()
        );

        FileUploadResponse response = fileStorageService.storeFile(imageFile);
        Path savedPath = Paths.get("uploads").toAbsolutePath().normalize().resolve(response.getStoredFileName());
        createdFiles.add(savedPath);

        assertFalse(fileStorageService.isCloudinaryConfigured());
        assertEquals(MessageType.IMAGE, response.getMessageType());
        assertTrue(response.getFileUrl().startsWith("/uploads/"));
        assertTrue(response.getStoredFileName().endsWith(".png"));
        assertTrue(Files.exists(savedPath));
    }

    @Test
    @DisplayName("Should store PDF attachment with FILE type locally")
    void testStoreDocumentLocally() {
        MockMultipartFile docFile = new MockMultipartFile(
                "file",
                "report.pdf",
                MediaType.APPLICATION_PDF_VALUE,
                "pdf-content".getBytes()
        );

        FileUploadResponse response = fileStorageService.storeFile(docFile);
        Path savedPath = Paths.get("uploads").toAbsolutePath().normalize().resolve(response.getStoredFileName());
        createdFiles.add(savedPath);

        assertEquals(MessageType.FILE, response.getMessageType());
        assertTrue(response.getFileUrl().startsWith("/uploads/"));
        assertTrue(response.getStoredFileName().endsWith(".pdf"));
        assertTrue(Files.exists(savedPath));
    }

    @Test
    @DisplayName("Should reject empty file upload")
    void testRejectEmptyFile() {
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file",
                "empty.txt",
                MediaType.TEXT_PLAIN_VALUE,
                new byte[0]
        );

        assertThrows(InvalidDataException.class, () -> fileStorageService.storeFile(emptyFile));
    }

    @Test
    @DisplayName("Should reject path traversal filenames")
    void testRejectPathTraversalFilename() {
        MockMultipartFile maliciousFile = new MockMultipartFile(
                "file",
                "../hack.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "hack".getBytes()
        );

        assertThrows(InvalidDataException.class, () -> fileStorageService.storeFile(maliciousFile));
    }

    @Test
    @DisplayName("Should compute valid lowercase hex SHA-1 Cloudinary signature")
    void testGenerateCloudinarySignature() {
        String signature = fileStorageService.generateCloudinarySignature("chatpulse", 1700000000L, "my_secret");

        assertEquals(40, signature.length());
        assertEquals("503c3a950252a23252b6f6a4e7d4b0f209341de5", signature);
    }
}
