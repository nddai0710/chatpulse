package vn.daijava.controller.response;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import vn.daijava.common.MessageType;

import java.io.Serializable;

@Getter
@Setter
@Builder
public class FileUploadResponse implements Serializable {

    private String originalFileName;
    private String storedFileName;
    private String fileUrl;
    private String contentType;
    private long fileSize;
    private MessageType messageType;
}
