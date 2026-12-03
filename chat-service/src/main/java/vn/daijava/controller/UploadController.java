package vn.daijava.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import vn.daijava.controller.response.ApiResponse;
import vn.daijava.controller.response.FileUploadResponse;
import vn.daijava.service.FileStorageService;

@RestController
@RequestMapping("/upload")
@Tag(name = "Upload Controller")
@RequiredArgsConstructor
@Slf4j(topic = "UPLOAD-CONTROLLER")
public class UploadController {

    private final FileStorageService fileStorageService;

    @Operation(summary = "Upload file or image", description = "API upload attachment or avatar and get file URL")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse uploadFile(@RequestParam("file") MultipartFile file) {
        log.info("Received file upload request: originalName={}, size={}", file.getOriginalFilename(), file.getSize());

        FileUploadResponse response = fileStorageService.storeFile(file);

        return ApiResponse.builder()
                .status(HttpStatus.CREATED.value())
                .message("File uploaded successfully")
                .data(response)
                .build();
    }
}
