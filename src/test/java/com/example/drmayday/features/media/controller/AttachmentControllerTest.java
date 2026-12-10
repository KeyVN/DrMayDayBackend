package com.example.drmayday.features.media.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.features.media.dto.AttachmentResponse;
import com.example.drmayday.features.media.service.AttachmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AttachmentControllerTest {

    private MockMvc mockMvc;

    @Mock
    private AttachmentService attachmentService;

    @InjectMocks
    private AttachmentController attachmentController;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(attachmentController)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }


    @Nested
    @DisplayName("MEDIA_CREATE_ATTACHMENT")
    class Api_MEDIA_CREATE_ATTACHMENT_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the attachment operation for a valid file")
        void createAttachment_validFile_returnsCreated() throws Exception {
            MockMultipartFile file = new MockMultipartFile("file", "lesion.jpg", "image/jpeg", new byte[]{1, 2, 3});
            AttachmentResponse response = AttachmentResponse.builder()
                    .attachmentId("101")
                    .recordId("10")
                    .originalFileName("lesion.jpg")
                    .url("http://localhost:9000/drmayday/attachments/lesion.jpg")
                    .fileFormat("jpg")
                    .mediaType("IMAGE")
                    .sizeBytes(3L)
                    .purposeCategory("Tổn thương da")
                    .fileDescription("Ảnh cận cảnh")
                    .createdAt(OffsetDateTime.now())
                    .build();

            when(attachmentService.createAttachment(any(), eq("10"), eq("Tổn thương da"), eq("Ảnh cận cảnh")))
                    .thenReturn(response);

            mockMvc.perform(multipart("/api/v1/attachments")
                            .file(file)
                            .param("record_id", "10")
                            .param("phan_loai_muc_dich", "Tổn thương da")
                            .param("mo_ta_tep", "Ảnh cận cảnh"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.attachment_id").value("101"))
                    .andExpect(jsonPath("$.data.record_id").value("10"))
                    .andExpect(jsonPath("$.data.ten_tep_goc").value("lesion.jpg"));
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachment operation for a missing file")
        void createAttachment_missingFile_returnsBadRequest() throws Exception {
            when(attachmentService.createAttachment(eq(null), eq("10"), any(), any()))
                    .thenThrow(new AppException(ErrorCode.IMAGE_FILE_REQUIRED, "Tệp hình ảnh là bắt buộc"));

            mockMvc.perform(multipart("/api/v1/attachments").param("record_id", "10"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("6001"));
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachment operation for a missing record ID")
        void createAttachment_missingRecordId_returnsBadRequest() throws Exception {
            MockMultipartFile file = new MockMultipartFile("file", "test.jpg", "image/jpeg", new byte[]{1});
            when(attachmentService.createAttachment(any(), eq(null), any(), any()))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER, "record_id is required"));

            mockMvc.perform(multipart("/api/v1/attachments").file(file))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachment operation for a foreign record")
        void createAttachment_foreignRecord_returnsForbidden() throws Exception {
            MockMultipartFile file = new MockMultipartFile("file", "test.jpg", "image/jpeg", new byte[]{1});
            when(attachmentService.createAttachment(any(), eq("99"), any(), any()))
                    .thenThrow(new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA));

            mockMvc.perform(multipart("/api/v1/attachments").file(file).param("record_id", "99"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3106"));
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachment operation for a missing record")
        void createAttachment_missingRecord_returnsNotFound() throws Exception {
            MockMultipartFile file = new MockMultipartFile("file", "test.jpg", "image/jpeg", new byte[]{1});
            when(attachmentService.createAttachment(any(), eq("999"), any(), any()))
                    .thenThrow(new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));

            mockMvc.perform(multipart("/api/v1/attachments").file(file).param("record_id", "999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("4001"));
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachment operation for an oversized file")
        void createAttachment_oversizedFile_returnsPayloadTooLarge() throws Exception {
            MockMultipartFile file = new MockMultipartFile("file", "large.jpg", "image/jpeg", new byte[]{1});
            when(attachmentService.createAttachment(any(), eq("10"), any(), any()))
                    .thenThrow(new MaxUploadSizeExceededException(5 * 1024 * 1024L));

            mockMvc.perform(multipart("/api/v1/attachments").file(file).param("record_id", "10"))
                    .andExpect(status().isContentTooLarge())
                    .andExpect(jsonPath("$.code").value("6003"));
        }

        @Test
        @DisplayName("[Alternate Path] Accepts upstream English multipart params purpose_category and file_description")
        void createAttachment_englishMultipartAliases_forwardToService() throws Exception {
            MockMultipartFile file = new MockMultipartFile("file", "lesion.jpg", "image/jpeg", new byte[]{1, 2, 3});
            AttachmentResponse response = AttachmentResponse.builder()
                    .attachmentId("102")
                    .recordId("10")
                    .originalFileName("lesion.jpg")
                    .purposeCategory("Tổn thương da")
                    .fileDescription("Ảnh cận cảnh")
                    .build();

            when(attachmentService.createAttachment(any(), eq("10"), eq("Tổn thương da"), eq("Ảnh cận cảnh")))
                    .thenReturn(response);

            mockMvc.perform(multipart("/api/v1/attachments")
                            .file(file)
                            .param("record_id", "10")
                            .param("purpose_category", "Tổn thương da")
                            .param("file_description", "Ảnh cận cảnh"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.attachment_id").value("102"));
        }
    }

    @Nested
    @DisplayName("MEDIA_GET_ATTACHMENTS")
    class Api_MEDIA_GET_ATTACHMENTS_Tests {

        @Test
        @DisplayName("[Happy Path] Exercises the attachments operation for a valid record")
        void getAttachments_validRecord_returnsList() throws Exception {
            AttachmentResponse a = AttachmentResponse.builder()
                    .attachmentId("1").recordId("10").originalFileName("img1.jpg").build();
            when(attachmentService.getAttachments("10")).thenReturn(List.of(a));

            mockMvc.perform(get("/api/v1/attachments").param("record_id", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].attachment_id").value("1"))
                    .andExpect(jsonPath("$.data[0].ten_tep_goc").value("img1.jpg"));
        }

        @Test
        @DisplayName("[Unhappy Path] Exercises the attachments operation for an invalid record")
        void getAttachments_invalidRecord_returnsExpectedErrors() throws Exception {
            when(attachmentService.getAttachments(null))
                    .thenThrow(new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER));
            mockMvc.perform(get("/api/v1/attachments"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));

            when(attachmentService.getAttachments("99"))
                    .thenThrow(new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA));
            mockMvc.perform(get("/api/v1/attachments").param("record_id", "99"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3106"));

            when(attachmentService.getAttachments("999"))
                    .thenThrow(new AppException(ErrorCode.MEDICAL_RECORD_NOT_FOUND));
            mockMvc.perform(get("/api/v1/attachments").param("record_id", "999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("4001"));
        }
    }

    @Nested
    @DisplayName("MEDIA_DELETE_ATTACHMENT")
    class Api_MEDIA_DELETE_ATTACHMENT_Tests {

        @Test
        @DisplayName("[Alternate Path] Exercises the attachment operation for valid and invalid IDs")
        void deleteAttachment_validAndInvalidIds_returnsExpectedStatuses() throws Exception {
            mockMvc.perform(delete("/api/v1/attachments/101"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            doThrow(new AppException(ErrorCode.ATTACHMENT_NOT_FOUND)).when(attachmentService).deleteAttachment("999");
            mockMvc.perform(delete("/api/v1/attachments/999"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("6005"));

            doThrow(new AppException(ErrorCode.CANNOT_ACCESS_ANOTHER_USER_DATA)).when(attachmentService).deleteAttachment("99");
            mockMvc.perform(delete("/api/v1/attachments/99"))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("3106"));

            doThrow(new AppException(ErrorCode.ATTACHMENT_IN_USE)).when(attachmentService).deleteAttachment("100");
            mockMvc.perform(delete("/api/v1/attachments/100"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("6007"));
        }
    }

}
