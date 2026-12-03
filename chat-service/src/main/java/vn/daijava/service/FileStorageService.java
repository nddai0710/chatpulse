package vn.daijava.service;

import org.springframework.web.multipart.MultipartFile;
import vn.daijava.controller.response.FileUploadResponse;

public interface FileStorageService {

    FileUploadResponse storeFile(MultipartFile file);
}
