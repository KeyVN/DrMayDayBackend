package com.example.drmayday.features.media.service;

import com.example.drmayday.features.media.dto.AttachmentResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface AttachmentService {

    /** MEDIA_CREATE_ATTACHMENT - Stores an uploaded file and creates its record-linked metadata. */
    AttachmentResponse createAttachment(MultipartFile file, String recordId, String phanLoaiMucDich, String moTaTep);

    /** MEDIA_GET_ATTACHMENTS - Returns the attachments for an accessible medical record. */
    List<AttachmentResponse> getAttachments(String recordId);

    /** MEDIA_DELETE_ATTACHMENT - Removes the metadata and the physical stored file if unused. */
    void deleteAttachment(String attachmentId);
}
