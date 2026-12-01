package com.example.drmayday.features.media.service;

import com.example.drmayday.features.media.dto.AttachmentResponse;
import com.example.drmayday.features.media.dto.ImageAttachmentResponse;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AttachmentService {

    AttachmentResponse createAttachment(MultipartFile file, String recordId, String phanLoaiMucDich, String moTaTep);

    List<AttachmentResponse> getAttachments(String recordId);

    void deleteAttachment(String attachmentId);

    ImageAttachmentResponse createImageAttachment(
            MultipartFile file,
            String medicalRecordId,
            String questionId,
            String mediaType,
            String category,
            String description);

    ImageAttachmentResponse getImageAttachment(String attachmentId);

    void deleteImageAttachment(String attachmentId);

    ImageContentResource loadImageAttachmentContent(String attachmentId);

    ImageContentResource loadSignedImageAttachmentContent(String attachmentId, Long exp, String sig);

    record ImageContentResource(
            Resource resource,
            MediaType contentType,
            String fileName
    ) {}
}
