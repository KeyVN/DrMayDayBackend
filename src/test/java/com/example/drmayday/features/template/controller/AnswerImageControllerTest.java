package com.example.drmayday.features.template.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.media.dto.ImageAttachmentResponse;
import com.example.drmayday.features.template.dto.AnswerImageLinkResponse;
import com.example.drmayday.features.template.dto.LinkAnswerImageRequest;
import com.example.drmayday.features.template.service.AnswerImageService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = AnswerImageControllerTest.TestWebConfiguration.class)
class AnswerImageControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity(prePostEnabled = true)
    @Import({AnswerImageController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain answerImageTestSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AnswerImageService answerImageService;

    private static UserPrincipal patientUser() {
        return UserPrincipal.create(50L, 2L, "0912345678", "benh_nhan");
    }

    private static UserPrincipal nurseUser() {
        return UserPrincipal.create(60L, 6L, "0912345670", "dieu_duong");
    }

    private static AnswerImageLinkResponse sampleLinkResponse(String medicalRecordId) {
        OffsetDateTime timestamp = OffsetDateTime.parse("2026-12-01T03:00:00Z");
        return AnswerImageLinkResponse.builder()
                .id("101")
                .medicalRecordId(medicalRecordId)
                .questionId("q-has-rash")
                .optionValue("yes")
                .attachmentId("12")
                .attachment(ImageAttachmentResponse.builder()
                        .id("12")
                        .attachmentId("12")
                        .fileUrl("http://localhost:8080/api/v1/image-attachments/12/content")
                        .mediaType("IMAGE")
                        .category("dynamic_form")
                        .description("Ảnh nốt mẩn")
                        .sizeBytes(2048L)
                        .mimeType("image/jpeg")
                        .createdAt(timestamp)
                        .build())
                .createdAt(timestamp)
                .build();
    }

    @Nested
    @DisplayName("ANSIMG01_LINK")
    class LinkTests {

        @Test
        @DisplayName("[Happy Path] Phase 1 (medical_record_id == null) returns 201 and OMITS medical_record_id key for Zod")
        void linkAnswerImage_phase1Draft_omitsMedicalRecordIdFromJson() throws Exception {
            when(answerImageService.linkAnswerImage(any(LinkAnswerImageRequest.class)))
                    .thenReturn(sampleLinkResponse(null));

            mockMvc.perform(post("/api/v1/answer-images")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "question_id": "q-has-rash",
                                      "option_value": "yes",
                                      "attachment_id": "12"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("101"))
                    .andExpect(jsonPath("$.data.medical_record_id").doesNotExist())
                    .andExpect(jsonPath("$.data.question_id").value("q-has-rash"))
                    .andExpect(jsonPath("$.data.option_value").value("yes"))
                    .andExpect(jsonPath("$.data.attachment_id").value("12"))
                    .andExpect(jsonPath("$.data.attachment.id").value("12"))
                    .andExpect(jsonPath("$.data.attachment.file_url")
                            .value("http://localhost:8080/api/v1/image-attachments/12/content"))
                    .andExpect(jsonPath("$.data.attachment.mime_type").value("image/jpeg"))
                    .andExpect(jsonPath("$.data.created_at").isString())
                    .andExpect(jsonPath("$.data.created_at").value("2026-12-01T03:00:00Z"));
        }

        @Test
        @DisplayName("[Happy Path] Phase 2 (medical_record_id present) returns 201 with medical_record_id string")
        void linkAnswerImage_phase2WithRecord_includesMedicalRecordId() throws Exception {
            when(answerImageService.linkAnswerImage(any(LinkAnswerImageRequest.class)))
                    .thenReturn(sampleLinkResponse("10"));

            mockMvc.perform(post("/api/v1/answer-images")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "medical_record_id": "10",
                                      "question_id": "q-has-rash",
                                      "option_value": "yes",
                                      "attachment_id": "12"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.medical_record_id").value("10"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing required fields returns 2001 (400)")
        void linkAnswerImage_missingRequiredFields_returns2001() throws Exception {
            mockMvc.perform(post("/api/v1/answer-images")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "option_value": "yes"
                                    }
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }

        @Test
        @DisplayName("[Unhappy Path] Maps 1008, 1009, 1010, and 9994 error codes accurately")
        void linkAnswerImage_serviceErrors_returnExpectedHttpAndCodes() throws Exception {
            String validBody = """
                    {
                      "question_id": "q-has-rash",
                      "attachment_id": "12"
                    }
                    """;

            doThrow(new AppException(ErrorCode.SLIDE_ATTACHMENT_LIMIT))
                    .when(answerImageService).linkAnswerImage(any());
            mockMvc.perform(post("/api/v1/answer-images")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validBody))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("1008"));

            doThrow(new AppException(ErrorCode.SLIDE_FORBIDDEN))
                    .when(answerImageService).linkAnswerImage(any());
            mockMvc.perform(post("/api/v1/answer-images")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validBody))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));

            doThrow(new AppException(ErrorCode.SLIDE_CONFLICT))
                    .when(answerImageService).linkAnswerImage(any());
            mockMvc.perform(post("/api/v1/answer-images")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validBody))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"));

            doThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND))
                    .when(answerImageService).linkAnswerImage(any());
            mockMvc.perform(post("/api/v1/answer-images")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(validBody))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));
        }

        @Test
        @DisplayName("[Security] Disallowed role is rejected by @PreAuthorize")
        void linkAnswerImage_nurseRole_rejected() throws Exception {
            mockMvc.perform(post("/api/v1/answer-images")
                            .with(user(nurseUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "question_id": "q-has-rash",
                                      "attachment_id": "12"
                                    }
                                    """))
                    .andExpect(status().isForbidden());
        }
    }

    @Nested
    @DisplayName("ANSIMG03_GET")
    class GetTests {

        @Test
        @DisplayName("[Happy Path] GET /api/v1/answer-images forwards filters and omits null medical_record_id")
        void getAnswerImages_returnsFilteredLinks() throws Exception {
            when(answerImageService.getAnswerImages(null, "q-has-rash"))
                    .thenReturn(List.of(sampleLinkResponse(null)));

            mockMvc.perform(get("/api/v1/answer-images")
                            .param("question_id", "q-has-rash")
                            .with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].id").value("101"))
                    .andExpect(jsonPath("$.data[0].medical_record_id").doesNotExist());

            verify(answerImageService).getAnswerImages(null, "q-has-rash");
        }
    }

    @Nested
    @DisplayName("ANSIMG04_DELETE")
    class DeleteTests {

        @Test
        @DisplayName("[Happy Path & Unhappy Path] DELETE /api/v1/answer-images/{id} unlinks or maps errors")
        void unlinkAnswerImage_returnsOkOrExpectedErrorCodes() throws Exception {
            mockMvc.perform(delete("/api/v1/answer-images/101").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            verify(answerImageService).unlinkAnswerImage("101");

            doThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND))
                    .when(answerImageService).unlinkAnswerImage("999");
            mockMvc.perform(delete("/api/v1/answer-images/999").with(user(patientUser())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));
        }
    }
}
