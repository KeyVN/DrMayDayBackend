package com.example.drmayday.features.media.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.media.dto.ImageAttachmentResponse;
import com.example.drmayday.features.media.service.AttachmentService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/v1/image-attachments")
public class ImageAttachmentController {

    private final AttachmentService attachmentService;

    public ImageAttachmentController(AttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<ImageAttachmentResponse>> uploadImageAttachment(
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "medical_record_id", required = false) String medicalRecordId,
            @RequestParam(value = "question_id", required = false) String questionId,
            @RequestParam(value = "media_type", required = false) String mediaType,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "description", required = false) String description) {

        ImageAttachmentResponse response = attachmentService.createImageAttachment(
                file, medicalRecordId, questionId, mediaType, category, description);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(response));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<ImageAttachmentResponse>> getImageAttachment(
            @PathVariable("id") String id) {

        ImageAttachmentResponse response = attachmentService.getImageAttachment(id);
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @GetMapping("/{id}/content")
    public ResponseEntity<Resource> getImageAttachmentContent(
            @PathVariable("id") String id,
            @RequestParam(value = "exp", required = false) Long exp,
            @RequestParam(value = "sig", required = false) String sig) {

        AttachmentService.ImageContentResource content = (exp != null || sig != null)
                ? attachmentService.loadSignedImageAttachmentContent(id, exp, sig)
                : attachmentService.loadImageAttachmentContent(id);
        boolean isImage = content.contentType() != null && "image".equalsIgnoreCase(content.contentType().getType());
        ContentDisposition disposition = (isImage ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(content.fileName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(content.contentType())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; sandbox")
                .body(content.resource());
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<Void>> deleteImageAttachment(
            @PathVariable("id") String id) {

        attachmentService.deleteImageAttachment(id);
        return ResponseEntity.ok(BaseResponse.success("Xóa tệp đính kèm thành công", null));
    }
}
