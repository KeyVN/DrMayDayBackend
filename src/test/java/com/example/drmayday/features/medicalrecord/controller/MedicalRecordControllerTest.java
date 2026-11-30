package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.media.dto.ImageAttachmentResponse;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.MedicalRecordService;
import com.example.drmayday.features.template.dto.TemplateResponse;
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

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = MedicalRecordControllerTest.TestWebConfiguration.class)
class MedicalRecordControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity(prePostEnabled = true)
    @Import({MedicalRecordController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain medicalRecordTestSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MedicalRecordService medicalRecordService;

    private static UserPrincipal patientUser() {
        return UserPrincipal.create(50L, 9L, "0912345678", "benh_nhan");
    }

    private static UserPrincipal doctorUser() {
        return UserPrincipal.create(30L, 12L, "0900000002", "bac_si");
    }

    private static SlideMedicalRecordSummaryResponse sampleSummary(String status, String doctorAccountId) {
        OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T03:00:00Z");
        return SlideMedicalRecordSummaryResponse.builder()
                .id("101")
                .patientId("9")
                .patientName("Nguyễn Văn An")
                .templateId("tmpl-urticaria-v1")
                .templateName("Phiếu khám Mề đay mãn tính")
                .assignedDoctorId(doctorAccountId)
                .assignedDoctorName(doctorAccountId != null ? "BS. Trần Minh Khoa" : null)
                .status(status)
                .instructions("completed".equals(status) ? "Tái khám sau 14 ngày" : null)
                .createdAt(ts)
                .updatedAt(ts)
                .completedAt("completed".equals(status) ? ts : null)
                .build();
    }

    private static SlideMedicalRecordDetailResponse sampleDetail(String status, String doctorAccountId) {
        OffsetDateTime ts = OffsetDateTime.parse("2026-12-01T03:00:00Z");
        SlideMedicalRecordAnswerResponse answer = SlideMedicalRecordAnswerResponse.builder()
                .id("1")
                .questionId("q-has-rash")
                .questionOptionId("opt-rash-yes")
                .answerText("yes")
                .answerValue("yes")
                .attachments(List.of(ImageAttachmentResponse.builder()
                        .id("55")
                        .fileUrl("http://localhost:8080/api/v1/image-attachments/55/content")
                        .build()))
                .updatedAt(ts)
                .build();

        return SlideMedicalRecordDetailResponse.fromSummary(
                sampleSummary(status, doctorAccountId),
                TemplateResponse.builder()
                        .id("tmpl-urticaria-v1")
                        .name("Phiếu khám Mề đay mãn tính")
                        .version("1")
                        .isActive(true)
                        .sections(List.of())
                        .build(),
                List.of(answer)
        );
    }

    @Nested
    @DisplayName("MEDREC01_02_03_CLASSIFY_AND_CREATE")
    class ClassifyAndCreateTests {

        @Test
        @DisplayName("[Happy Path] GET /api/v1/medical-records/classify-questions returns active questions")
        void getClassifyQuestions_returns200() throws Exception {
            when(medicalRecordService.getClassifyQuestions()).thenReturn(List.of(
                    ClassifyQuestionResponse.builder()
                            .id("cq-2")
                            .questionText("Thời gian xuất hiện triệu chứng?")
                            .order(2)
                            .templateId("tmpl-urticaria-v1")
                            .options(List.of(ClassifyQuestionResponse.OptionResponse.builder()
                                    .id("opt-cq-3")
                                    .optionValue("acute_lt_6w")
                                    .optionLabel("Dưới 6 tuần (Cấp tính)")
                                    .templateId("tmpl-urticaria-acute-v1")
                                    .build()))
                            .build()
            ));

            mockMvc.perform(get("/api/v1/medical-records/classify-questions").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].id").value("cq-2"))
                    .andExpect(jsonPath("$.data[0].options[0].template_id").value("tmpl-urticaria-acute-v1"));
        }

        @Test
        @DisplayName("[Happy Path] POST /api/v1/medical-records/classify accepts Mobile payload and returns template")
        void classifyTemplate_returns200() throws Exception {
            when(medicalRecordService.classifyTemplate(any(ClassifyTemplateRequest.class)))
                    .thenReturn(ClassifyTemplateResponse.builder()
                            .templateId("tmpl-urticaria-acute-v1")
                            .templateName("Phiếu khám Mề đay cấp tính")
                            .reason("Phù hợp với lựa chọn dưới 6 tuần")
                            .build());

            mockMvc.perform(post("/api/v1/medical-records/classify")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "answers": [
                                        {
                                          "question_id": "cq-2",
                                          "option_id": "opt-cq-3",
                                          "option_value": "acute_lt_6w"
                                        }
                                      ]
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.template_id").value("tmpl-urticaria-acute-v1"));
        }

        @Test
        @DisplayName("[Happy Path & Unhappy Path] POST /api/v1/medical-records accepts Mobile payload (with or without attachments) and maps 201 / 1010")
        void createSlideMedicalRecord_returns201AndMaps1010() throws Exception {
            when(medicalRecordService.createSlideMedicalRecord(any(SlideCreateMedicalRecordRequest.class)))
                    .thenReturn(sampleDetail("pending", null));

            mockMvc.perform(post("/api/v1/medical-records")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "template_id": "tmpl-urticaria-v1",
                                      "status": "pending",
                                      "answers": [
                                        {
                                          "question_id": "q-has-rash",
                                          "question_option_id": "opt-rash-yes",
                                          "answer_text": "yes",
                                          "answer_value": "yes",
                                          "attachments": [{"id": "55", "file_url": "http://localhost/55"}]
                                        }
                                      ]
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("101"))
                    .andExpect(jsonPath("$.data.patient_id").value("9"))
                    .andExpect(jsonPath("$.data.template_id").value("tmpl-urticaria-v1"))
                    .andExpect(jsonPath("$.data.assigned_doctor_id").value(nullValue()))
                    .andExpect(jsonPath("$.data.created_at").isString())
                    .andExpect(jsonPath("$.data.answers[0].attachments[0].id").value("55"));

            when(medicalRecordService.createSlideMedicalRecord(any(SlideCreateMedicalRecordRequest.class)))
                    .thenThrow(new AppException(ErrorCode.SLIDE_CONFLICT));

            mockMvc.perform(post("/api/v1/medical-records")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "template_id": "tmpl-urticaria-v1",
                                      "answers": []
                                    }
                                    """))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"));
        }
    }

    @Nested
    @DisplayName("MEDREC04_05_06_08_13_LIST_AND_READ")
    class ListAndReadTests {

        @Test
        @DisplayName("[Happy Path] GET /api/v1/medical-records/my-records returns Slide paginated summary for PATIENT")
        void getMyRecords_patient_returnsSlidePage() throws Exception {
            when(medicalRecordService.getMySlideMedicalRecords("pending", 1, 20))
                    .thenReturn(SlidePaginatedResponse.<SlideMedicalRecordSummaryResponse>builder()
                            .items(List.of(sampleSummary("pending", null)))
                            .page(1)
                            .limit(20)
                            .totalRecords(1L)
                            .totalPages(1)
                            .build());

            mockMvc.perform(get("/api/v1/medical-records/my-records")
                            .param("status", "pending")
                            .with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.page").value(1))
                    .andExpect(jsonPath("$.data.limit").value(20))
                    .andExpect(jsonPath("$.data.total_records").value(1))
                    .andExpect(jsonPath("$.data.total_pages").value(1))
                    .andExpect(jsonPath("$.data.items[0].id").value("101"))
                    .andExpect(jsonPath("$.data.content").doesNotExist());
        }

        @Test
        @DisplayName("[Happy Path & Security] GET /api/v1/medical-records supports patient name, size fallback, and returns 403 code 1009 for PATIENT")
        void listMedicalRecords_doctorWorksAndPatientForbidden1009() throws Exception {
            when(medicalRecordService.listSlideMedicalRecords("pending", "Nguyễn Văn An", "30", 1, 5))
                    .thenReturn(SlidePaginatedResponse.<SlideMedicalRecordSummaryResponse>builder()
                            .items(List.of(sampleSummary("pending", null)))
                            .page(1)
                            .limit(5)
                            .totalRecords(1L)
                            .totalPages(1)
                            .build());

            mockMvc.perform(get("/api/v1/medical-records")
                            .param("status", "pending")
                            .param("patient_id", "Nguyễn Văn An")
                            .param("assigned_doctor_id", "30")
                            .param("page", "1")
                            .param("size", "5")
                            .with(user(doctorUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.limit").value(5))
                    .andExpect(jsonPath("$.data.items[0].patient_name").value("Nguyễn Văn An"));

            mockMvc.perform(get("/api/v1/medical-records").with(user(patientUser())))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }

        @Test
        @DisplayName("[Happy Path] GET /{id}/summary and GET /{id} return Slide Summary and Detail")
        void getSummaryAndDetail_returnsSlideSchemas() throws Exception {
            when(medicalRecordService.getSlideMedicalRecordSummary("101"))
                    .thenReturn(sampleSummary("in_progress", "30"));
            when(medicalRecordService.getSlideMedicalRecordDetail("101"))
                    .thenReturn(sampleDetail("in_progress", "30"));

            mockMvc.perform(get("/api/v1/medical-records/101/summary").with(user(doctorUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.assigned_doctor_id").value("30"));

            mockMvc.perform(get("/api/v1/medical-records/101").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.template.id").value("tmpl-urticaria-v1"))
                    .andExpect(jsonPath("$.data.answers[0].question_id").value("q-has-rash"));
        }
    }

    @Nested
    @DisplayName("MEDREC07_10_11_AND_LEGACY")
    class ClaimAnswersCloseAndLegacyTests {

        @Test
        @DisplayName("[Happy Path & Security] POST /{id}/claim returns 200 for doctor and 403 code 1009 for patient")
        void claimMedicalRecord_doctorSucceedsPatientForbidden1009() throws Exception {
            when(medicalRecordService.claimSlideMedicalRecord("101"))
                    .thenReturn(sampleSummary("in_progress", "30"));

            mockMvc.perform(post("/api/v1/medical-records/101/claim").with(user(doctorUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.status").value("in_progress"))
                    .andExpect(jsonPath("$.data.assigned_doctor_id").value("30"));

            mockMvc.perform(post("/api/v1/medical-records/101/claim").with(user(patientUser())))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));
        }

        @Test
        @DisplayName("[Happy Path] PUT /{id}/answers and POST /{id}/close accept Mobile payloads")
        void upsertAnswersAndClose_returnsUpdatedDetail() throws Exception {
            when(medicalRecordService.upsertSlideAnswers(eq("101"), any(SlideUpsertAnswersRequest.class)))
                    .thenReturn(sampleDetail("in_progress", "30"));
            when(medicalRecordService.closeSlideMedicalRecord(eq("101"), any(SlideCloseMedicalRecordRequest.class)))
                    .thenReturn(sampleDetail("completed", "30"));

            mockMvc.perform(put("/api/v1/medical-records/101/answers")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "answers": [
                                        {
                                          "question_id": "q-doctor-diagnosis",
                                          "question_option_id": null,
                                          "answer_text": "CSU",
                                          "answer_value": "CSU"
                                        }
                                      ]
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.id").value("101"));

            mockMvc.perform(post("/api/v1/medical-records/101/close")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "status": "completed",
                                      "instructions": "Tái khám sau 14 ngày"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.status").value("completed"))
                    .andExpect(jsonPath("$.data.instructions").value("Tái khám sau 14 ngày"))
                    .andExpect(jsonPath("$.data.completed_at").isString());
        }

        @Test
        @DisplayName("[Legacy Preserved] PUT/DELETE /{id} and PUT /self-history remain functional")
        void legacyEndpoints_remainIntact() throws Exception {
            when(medicalRecordService.updateMedicalRecord(eq("101"), any(UpdateMedicalRecordRequest.class)))
                    .thenReturn(MedicalRecordResponse.builder().recordId(101L).trangThai("in_progress").build());
            when(medicalRecordService.upsertSelfHistory(any(UpsertSelfHistoryRequest.class)))
                    .thenReturn(SelfHistoryResponse.builder().recordId(101L).created(false).build());

            mockMvc.perform(put("/api/v1/medical-records/101")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"in_progress\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.record_id").value(101));

            mockMvc.perform(delete("/api/v1/medical-records/101").with(user(doctorUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
            verify(medicalRecordService).deleteMedicalRecord("101");

            mockMvc.perform(put("/api/v1/medical-records/self-history")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"record_id\":101}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
        }
    }
}
