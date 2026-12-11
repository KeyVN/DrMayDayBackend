package com.example.drmayday.features.media.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.media.dto.ImageAttachmentResponse;
import com.example.drmayday.features.media.service.AttachmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.OffsetDateTime;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ImageAttachmentControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AttachmentService attachmentService;

    @InjectMocks
    private ImageAttachmentController imageAttachmentController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(imageAttachmentController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Nested
    @DisplayName("SLIDE8_IMG01_UPLOAD")
    class UploadTests {

        @Test
        @DisplayName("[Happy Path] Uploads image without medical_record_id and returns Slide 8 ImageAttachmentResponse")
        void uploadImageAttachment_withoutMedicalRecordId_returnsCreated() throws Exception {
            MockMultipartFile file = new MockMultipartFile("file", "lesion.jpg", "image/jpeg", new byte[]{1, 2, 3});
            ImageAttachmentResponse response = ImageAttachmentResponse.builder()
                    .id("12")
                    .attachmentId("12")
                    .fileUrl("http://localhost:8080/api/v1/image-attachments/12/content")
                    .mediaType("IMAGE")
                    .category("lesion")
                    .description("Mặt trước cẳng tay")
                    .sizeBytes(3L)
                    .mimeType("image/jpeg")
                    .createdAt(OffsetDateTime.parse("2026-12-01T03:00:00Z"))
                    .build();

            when(attachmentService.createImageAttachment(
                    any(), isNull(), eq("q-1"), eq("IMAGE"), eq("lesion"), eq("Mặt trước cẳng tay")))
                    .thenReturn(response);

            mockMvc.perform(multipart("/api/v1/image-attachments/upload")
                            .file(file)
                            .param("question_id", "q-1")
                            .param("media_type", "IMAGE")
                            .param("category", "lesion")
                            .param("description", "Mặt trước cẳng tay"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("12"))
                    .andExpect(jsonPath("$.data.attachment_id").value("12"))
                    .andExpect(jsonPath("$.data.file_url").value("http://localhost:8080/api/v1/image-attachments/12/content"))
                    .andExpect(jsonPath("$.data.media_type").value("IMAGE"))
                    .andExpect(jsonPath("$.data.category").value("lesion"))
                    .andExpect(jsonPath("$.data.description").value("Mặt trước cẳng tay"))
                    .andExpect(jsonPath("$.data.size_bytes").value(3))
                    .andExpect(jsonPath("$.data.mime_type").value("image/jpeg"))
                    .andExpect(jsonPath("$.data.created_at").exists());
        }

        @Test
        @DisplayName("[Happy Path] Uploads image with medical_record_id and omits null optional fields")
        void uploadImageAttachment_withMedicalRecordId_omitsNullFields() throws Exception {
            MockMultipartFile file = new MockMultipartFile("file", "answer.png", "image/png", new byte[]{4, 5});
            ImageAttachmentResponse response = ImageAttachmentResponse.builder()
                    .id("15")
                    .attachmentId("15")
                    .fileUrl("http://localhost:8080/api/v1/image-attachments/15/content")
                    .mediaType("IMAGE")
                    .sizeBytes(2L)
                    .mimeType("image/png")
                    .createdAt(OffsetDateTime.parse("2026-12-01T03:05:00Z"))
                    .build();

            when(attachmentService.createImageAttachment(
                    any(), eq("10"), isNull(), isNull(), isNull(), isNull()))
                    .thenReturn(response);

            mockMvc.perform(multipart("/api/v1/image-attachments/upload")
                            .file(file)
                            .param("medical_record_id", "10"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("15"))
                    .andExpect(jsonPath("$.data.category").doesNotExist())
                    .andExpect(jsonPath("$.data.description").doesNotExist());
        }

        @Test
        @DisplayName("[Unhappy Path] Returns expected error envelopes for missing, oversized, invalid MIME, and forbidden upload")
        void uploadImageAttachment_errorCases_returnExpectedCodes() throws Exception {
            doThrow(new AppException(ErrorCode.IMAGE_FILE_REQUIRED))
                    .when(attachmentService).createImageAttachment(isNull(), isNull(), isNull(), isNull(), isNull(), isNull());

            mockMvc.perform(multipart("/api/v1/image-attachments/upload"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("6001"));

            MockMultipartFile file = new MockMultipartFile("file", "big.jpg", "image/jpeg", new byte[]{1});
            doThrow(new MaxUploadSizeExceededException(10L * 1024 * 1024))
                    .when(attachmentService).createImageAttachment(any(), isNull(), isNull(), isNull(), isNull(), isNull());

            mockMvc.perform(multipart("/api/v1/image-attachments/upload").file(file))
                    .andExpect(status().isContentTooLarge())
                    .andExpect(jsonPath("$.code").value("6003"));

            doThrow(new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Định dạng tệp không hợp lệ"))
                    .when(attachmentService).createImageAttachment(any(), eq("10"), isNull(), isNull(), isNull(), isNull());

            mockMvc.perform(multipart("/api/v1/image-attachments/upload")
                            .file(file)
                            .param("medical_record_id", "10"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2003"));

            doThrow(new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA))
                    .when(attachmentService).createImageAttachment(any(), eq("99"), isNull(), isNull(), isNull(), isNull());

            mockMvc.perform(multipart("/api/v1/image-attachments/upload")
                            .file(file)
                            .param("medical_record_id", "99"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3106"));
        }
    }

    @Nested
    @DisplayName("SLIDE8_IMG03_GET_AND_CONTENT")
    class GetTests {

        @Test
        @DisplayName("[Happy & Unhappy Path] Gets image attachment metadata by id")
        void getImageAttachment_returnsMetadataAndExpectedErrors() throws Exception {
            ImageAttachmentResponse response = ImageAttachmentResponse.builder()
                    .id("12")
                    .attachmentId("12")
                    .fileUrl("http://localhost:8080/api/v1/image-attachments/12/content")
                    .mediaType("IMAGE")
                    .mimeType("image/jpeg")
                    .sizeBytes(2048L)
                    .createdAt(OffsetDateTime.parse("2026-12-01T03:00:00Z"))
                    .build();
            when(attachmentService.getImageAttachment("12")).thenReturn(response);

            mockMvc.perform(get("/api/v1/image-attachments/12"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.id").value("12"))
                    .andExpect(jsonPath("$.data.file_url").value("http://localhost:8080/api/v1/image-attachments/12/content"));

            when(attachmentService.getImageAttachment("999"))
                    .thenThrow(new AppException(ErrorCode.ATTACHMENT_NOT_FOUND));
            mockMvc.perform(get("/api/v1/image-attachments/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("6005"));

            when(attachmentService.getImageAttachment("99"))
                    .thenThrow(new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA));
            mockMvc.perform(get("/api/v1/image-attachments/99"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3106"));
        }

        @Test
        @DisplayName("[Happy & Unhappy Path] Streams image attachment binary content with inline header")
        void getImageAttachmentContent_streamsResourceAndHandlesErrors() throws Exception {
            byte[] imageBytes = new byte[]{10, 20, 30};
            when(attachmentService.loadImageAttachmentContent("12"))
                    .thenReturn(new AttachmentService.ImageContentResource(
                            new ByteArrayResource(imageBytes),
                            MediaType.IMAGE_JPEG,
                            "lesion.jpg"
                    ));

            mockMvc.perform(get("/api/v1/image-attachments/12/content"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.IMAGE_JPEG_VALUE))
                    .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string("Content-Security-Policy", "default-src 'none'; sandbox"))
                    .andExpect(content().bytes(imageBytes));

            byte[] pdfBytes = new byte[]{'%', 'P', 'D', 'F', '-'};
            when(attachmentService.loadImageAttachmentContent("14"))
                    .thenReturn(new AttachmentService.ImageContentResource(
                            new ByteArrayResource(pdfBytes),
                            MediaType.APPLICATION_PDF,
                            "lab.pdf"
                    ));
            mockMvc.perform(get("/api/v1/image-attachments/14/content"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_PDF_VALUE))
                    .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment")))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string("Content-Security-Policy", "default-src 'none'; sandbox"))
                    .andExpect(content().bytes(pdfBytes));

            when(attachmentService.loadImageAttachmentContent("99"))
                    .thenThrow(new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA));
            mockMvc.perform(get("/api/v1/image-attachments/99/content"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3106"));

            when(attachmentService.loadImageAttachmentContent("13"))
                    .thenThrow(new AppException(ErrorCode.USER_NOT_AUTHENTICATED));
            mockMvc.perform(get("/api/v1/image-attachments/13/content"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("3003"));
        }

        @Test
        @DisplayName("[Happy & Unhappy Path] Routes signed content requests to loadSignedImageAttachmentContent and maps 3001/3002")
        void getImageAttachmentContent_withSignedParams_routesToSignedLoader() throws Exception {
            byte[] imageBytes = new byte[]{7, 8, 9};
            when(attachmentService.loadSignedImageAttachmentContent("12", 1800000000L, "valid-sig"))
                    .thenReturn(new AttachmentService.ImageContentResource(
                            new ByteArrayResource(imageBytes),
                            MediaType.IMAGE_PNG,
                            "signed.png"
                    ));

            mockMvc.perform(get("/api/v1/image-attachments/12/content")
                            .param("exp", "1800000000")
                            .param("sig", "valid-sig"))
                    .andExpect(status().isOk())
                    .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.IMAGE_PNG_VALUE))
                    .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("inline")))
                    .andExpect(content().bytes(imageBytes));

            verify(attachmentService, never()).loadImageAttachmentContent("12");

            when(attachmentService.loadSignedImageAttachmentContent("12", 1000L, "expired-sig"))
                    .thenThrow(new AppException(ErrorCode.TOKEN_EXPIRED, "URL đính kèm đã hết hạn"));
            mockMvc.perform(get("/api/v1/image-attachments/12/content")
                            .param("exp", "1000")
                            .param("sig", "expired-sig"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("3002"));

            when(attachmentService.loadSignedImageAttachmentContent("12", 1800000000L, null))
                    .thenThrow(new AppException(ErrorCode.TOKEN_INVALID, "Chữ ký URL đính kèm không hợp lệ"));
            mockMvc.perform(get("/api/v1/image-attachments/12/content")
                            .param("exp", "1800000000"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("3001"));
        }
    }

    @Nested
    @DisplayName("SLIDE8_IMG05_DELETE")
    class DeleteTests {

        @Test
        @DisplayName("[Happy & Unhappy Path] Deletes image attachment by id and maps errors")
        void deleteImageAttachment_returnsExpectedStatuses() throws Exception {
            mockMvc.perform(delete("/api/v1/image-attachments/12"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.message").value("Xóa tệp đính kèm thành công"));

            doThrow(new AppException(ErrorCode.ATTACHMENT_NOT_FOUND)).when(attachmentService).deleteImageAttachment("999");
            mockMvc.perform(delete("/api/v1/image-attachments/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("6005"));

            doThrow(new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA)).when(attachmentService).deleteImageAttachment("99");
            mockMvc.perform(delete("/api/v1/image-attachments/99"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3106"));

            doThrow(new AppException(ErrorCode.ATTACHMENT_IN_USE)).when(attachmentService).deleteImageAttachment("100");
            mockMvc.perform(delete("/api/v1/image-attachments/100"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("6007"));
        }
    }
}
