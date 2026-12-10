package com.example.drmayday.features.template.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.template.dto.CreateQuestionRequest;
import com.example.drmayday.features.template.dto.CreateSectionRequest;
import com.example.drmayday.features.template.dto.CreateTemplateRequest;
import com.example.drmayday.features.template.dto.TemplateOptionResponse;
import com.example.drmayday.features.template.dto.TemplateQuestionResponse;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.dto.TemplateSectionResponse;
import com.example.drmayday.features.template.dto.UpdateQuestionRequest;
import com.example.drmayday.features.template.dto.UpdateSectionRequest;
import com.example.drmayday.features.template.dto.UpdateTemplateRequest;
import com.example.drmayday.features.template.service.TemplateService;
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

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest
@ContextConfiguration(classes = TemplateControllerTest.TestWebConfiguration.class)
class TemplateControllerTest {

    @Configuration(proxyBeanMethods = false)
    @EnableWebSecurity
    @EnableMethodSecurity(prePostEnabled = true)
    @Import({TemplateController.class, GlobalExceptionHandler.class})
    static class TestWebConfiguration {

        @Bean
        SecurityFilterChain templateTestSecurityFilterChain(HttpSecurity http) throws Exception {
            return http
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                    .build();
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TemplateService templateService;

    private static UserPrincipal patientUser() {
        return UserPrincipal.create(50L, 2L, "0912345678", "benh_nhan");
    }

    private static UserPrincipal doctorUser() {
        return UserPrincipal.create(10L, 10L, "0900000002", "bac_si");
    }

    private static UserPrincipal adminUser() {
        return UserPrincipal.create(1L, 1L, "0900000001", "admin");
    }

    private static TemplateResponse sampleTemplate() {
        TemplateOptionResponse optYes = TemplateOptionResponse.builder()
                .id("opt-rash-yes")
                .optionValue("yes")
                .optionLabel("Có nổi mẩn")
                .triggerImageUpload(true)
                .order(1)
                .build();

        TemplateQuestionResponse qParent = TemplateQuestionResponse.builder()
                .id("q-has-rash")
                .sectionId("sec-patient-1")
                .questionText("Bạn có đang nổi mẩn đỏ?")
                .questionType("radio")
                .allowImage(true)
                .isRequired(true)
                .order(1)
                .maxImages(2)
                .options(List.of(optYes))
                .build();

        TemplateQuestionResponse qChild = TemplateQuestionResponse.builder()
                .id("q-rash-severity")
                .sectionId("sec-patient-1")
                .questionText("Mức độ lan rộng")
                .questionType("radio")
                .allowImage(false)
                .isRequired(true)
                .order(2)
                .parentQuestionId("q-has-rash")
                .showIfAnswer("yes")
                .conditionRules(List.of(Map.of("question_id", "q-has-rash", "operator", "eq", "value", "yes")))
                .options(List.of())
                .build();

        TemplateQuestionResponse qArrayChild = TemplateQuestionResponse.builder()
                .id("q-rash-note")
                .sectionId("sec-patient-1")
                .questionText("Mô tả chi tiết")
                .questionType("text")
                .allowImage(false)
                .isRequired(false)
                .order(3)
                .parentQuestionId("q-rash-severity")
                .showIfAnswer(List.of("moderate", "severe"))
                .placeholder("Nhập mô tả")
                .helpText("Mô tả vùng tổn thương")
                .options(List.of())
                .build();

        TemplateSectionResponse section = TemplateSectionResponse.builder()
                .id("sec-patient-1")
                .templateId("tmpl-urticaria-v1")
                .title("Thông tin triệu chứng (Bệnh nhân)")
                .description("Khai báo triệu chứng")
                .filledBy("patient")
                .order(1)
                .isRequired(true)
                .questions(List.of(qParent, qChild, qArrayChild))
                .build();

        return TemplateResponse.builder()
                .id("tmpl-urticaria-v1")
                .name("Phiếu khám Mề đay mãn tính")
                .description("Mẫu 4 tầng")
                .version("1")
                .isActive(true)
                .sections(List.of(section))
                .build();
    }

    @Nested
    @DisplayName("TMPL02_AND_TMPL03")
    class TemplateEndpointsTests {

        @Test
        @DisplayName("[Happy Path] GET /api/v1/templates returns 4-tier snake_case JSON array")
        void getTemplates_authenticated_returnsTemplates() throws Exception {
            when(templateService.getTemplates()).thenReturn(List.of(sampleTemplate()));

            mockMvc.perform(get("/api/v1/templates").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].id").value("tmpl-urticaria-v1"))
                    .andExpect(jsonPath("$.data[0].is_active").value(true))
                    .andExpect(jsonPath("$.data[0].sections[0].filled_by").value("patient"))
                    .andExpect(jsonPath("$.data[0].sections[0].is_required").value(true))
                    .andExpect(jsonPath("$.data[0].sections[0].questions[0].question_type").value("radio"))
                    .andExpect(jsonPath("$.data[0].sections[0].questions[0].allow_image").value(true))
                    .andExpect(jsonPath("$.data[0].sections[0].questions[0].max_images").value(2))
                    .andExpect(jsonPath("$.data[0].sections[0].questions[0].options[0].trigger_image_upload").value(true))
                    .andExpect(jsonPath("$.data[0].sections[0].questions[1].show_if_answer").value("yes"))
                    .andExpect(jsonPath("$.data[0].sections[0].questions[1].condition_rules[0].operator").value("eq"))
                    .andExpect(jsonPath("$.data[0].sections[0].questions[2].show_if_answer[0]").value("moderate"))
                    .andExpect(jsonPath("$.data[0].sections[0].questions[2].show_if_answer[1]").value("severe"));
        }

        @Test
        @DisplayName("[Happy Path & Unhappy Path] GET /api/v1/templates/{id} returns template or 9994 (404)")
        void getTemplateById_foundAndNotFound_returnsExpectedResponses() throws Exception {
            when(templateService.getTemplateById("tmpl-urticaria-v1")).thenReturn(sampleTemplate());

            mockMvc.perform(get("/api/v1/templates/tmpl-urticaria-v1").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.id").value("tmpl-urticaria-v1"))
                    .andExpect(jsonPath("$.data.sections[0].id").value("sec-patient-1"));

            when(templateService.getTemplateById("missing"))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));

            mockMvc.perform(get("/api/v1/templates/missing").with(user(patientUser())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));
        }

        @Test
        @DisplayName("[Security] Unauthenticated requests to /api/v1/templates are rejected")
        void getTemplates_unauthenticated_rejected() throws Exception {
            mockMvc.perform(get("/api/v1/templates"))
                    .andExpect(status().is4xxClientError());
        }
    }

    @Nested
    @DisplayName("SEC01_AND_QUES01")
    class SectionAndQuestionEndpointsTests {

        @Test
        @DisplayName("[Happy Path & Unhappy Path] GET /api/v1/templates/{id}/sections returns sections or 9994")
        void getSectionsByTemplate_returnsListOr404() throws Exception {
            when(templateService.getSectionsByTemplateId("tmpl-urticaria-v1"))
                    .thenReturn(sampleTemplate().getSections());

            mockMvc.perform(get("/api/v1/templates/tmpl-urticaria-v1/sections").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].id").value("sec-patient-1"))
                    .andExpect(jsonPath("$.data[0].template_id").value("tmpl-urticaria-v1"));

            when(templateService.getSectionsByTemplateId("unknown"))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));

            mockMvc.perform(get("/api/v1/templates/unknown/sections").with(user(patientUser())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));
        }

        @Test
        @DisplayName("[Happy Path & Unhappy Path] GET /api/v1/sections/{id}/questions returns questions or 9994")
        void getQuestionsBySection_returnsListOr404() throws Exception {
            when(templateService.getQuestionsBySectionId("sec-patient-1"))
                    .thenReturn(sampleTemplate().getSections().get(0).getQuestions());

            mockMvc.perform(get("/api/v1/sections/sec-patient-1/questions").with(user(patientUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].id").value("q-has-rash"))
                    .andExpect(jsonPath("$.data[0].section_id").value("sec-patient-1"))
                    .andExpect(jsonPath("$.data[0].options[0].option_value").value("yes"));

            when(templateService.getQuestionsBySectionId("unknown-sec"))
                    .thenThrow(new AppException(ErrorCode.SLIDE_NOT_FOUND));

            mockMvc.perform(get("/api/v1/sections/unknown-sec/questions").with(user(patientUser())))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("9994"));
        }
    }

    @Nested
    @DisplayName("SLIDE11_FORM_BUILDER_CRUD")
    class FormBuilderCrudTests {

        @Test
        @DisplayName("[Happy Path] GET /api/v1/templates/all returns all templates")
        void getAllTemplates_returnsOk() throws Exception {
            when(templateService.getAllTemplates()).thenReturn(List.of(sampleTemplate()));

            mockMvc.perform(get("/api/v1/templates/all").with(user(doctorUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data[0].id").value("tmpl-urticaria-v1"));
        }

        @Test
        @DisplayName("[Happy Path & Security] POST/PUT/DELETE /api/v1/templates enforce ADMIN/DOCTOR and return Slide codes")
        void templateCrud_validAndSecurity_behavesAsExpected() throws Exception {
            TemplateResponse created = TemplateResponse.builder()
                    .id("tmpl-new-v1")
                    .name("Phiếu khám mới")
                    .version("1")
                    .medicalRecordType("CAP")
                    .isActive(true)
                    .sections(List.of())
                    .build();

            when(templateService.createTemplate(any(CreateTemplateRequest.class))).thenReturn(created);

            mockMvc.perform(post("/api/v1/templates")
                            .with(user(adminUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "code_template": "tmpl-new-v1",
                                      "name": "Phiếu khám mới",
                                      "medical_record_type": "CAP",
                                      "is_active": "1"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("tmpl-new-v1"))
                    .andExpect(jsonPath("$.data.medical_record_type").value("CAP"));

            mockMvc.perform(post("/api/v1/templates")
                            .with(user(patientUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "name": "Không có quyền",
                                      "medical_record_type": "CAP"
                                    }
                                    """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));

            when(templateService.updateTemplate(eq("tmpl-new-v1"), any(UpdateTemplateRequest.class)))
                    .thenReturn(created);

            mockMvc.perform(put("/api/v1/templates/tmpl-new-v1")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "name": "Phiếu khám mới",
                                      "is_active": "0"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"))
                    .andExpect(jsonPath("$.data.id").value("tmpl-new-v1"));

            doThrow(new AppException(ErrorCode.SLIDE_CONFLICT, "Đang được sử dụng"))
                    .when(templateService).deleteTemplate("tmpl-in-use");

            mockMvc.perform(delete("/api/v1/templates/tmpl-in-use").with(user(adminUser())))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("1010"));

            doNothing().when(templateService).deleteTemplate("tmpl-new-v1");
            mockMvc.perform(delete("/api/v1/templates/tmpl-new-v1").with(user(adminUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
        }

        @Test
        @DisplayName("[Happy Path & Security] Section and Question CRUD endpoints work for DOCTOR/ADMIN and reject PATIENT")
        void sectionAndQuestionCrud_returnsExpectedResponses() throws Exception {
            TemplateSectionResponse sec = sampleTemplate().getSections().get(0);
            TemplateQuestionResponse ques = sec.getQuestions().get(0);

            when(templateService.createSection(eq("tmpl-urticaria-v1"), any(CreateSectionRequest.class)))
                    .thenReturn(sec);
            when(templateService.updateSection(eq("sec-patient-1"), any(UpdateSectionRequest.class)))
                    .thenReturn(sec);
            doNothing().when(templateService).deleteSection("sec-patient-1");

            mockMvc.perform(post("/api/v1/templates/tmpl-urticaria-v1/sections")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "title": "Thông tin triệu chứng (Bệnh nhân)",
                                      "filled_by": "patient",
                                      "order": 1,
                                      "is_required": "1"
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("sec-patient-1"));

            mockMvc.perform(put("/api/v1/templates/sections/sec-patient-1")
                            .with(user(adminUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "name": "Cập nhật tên section",
                                      "filled_by": "patdoc",
                                      "is_required": false
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            mockMvc.perform(delete("/api/v1/templates/sections/sec-patient-1").with(user(patientUser())))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("1009"));

            mockMvc.perform(delete("/api/v1/templates/sections/sec-patient-1").with(user(adminUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            when(templateService.createQuestion(eq("sec-patient-1"), any(CreateQuestionRequest.class)))
                    .thenReturn(ques);
            when(templateService.updateQuestion(eq("q-has-rash"), any(UpdateQuestionRequest.class)))
                    .thenReturn(ques);
            doNothing().when(templateService).deleteQuestion("q-has-rash");

            mockMvc.perform(post("/api/v1/templates/sections/sec-patient-1/questions")
                            .with(user(doctorUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "question_text": "Bạn có đang nổi mẩn đỏ?",
                                      "question_type": "radio",
                                      "allow_image": "1",
                                      "is_required": "1",
                                      "options": [
                                        {
                                          "option_value": "yes",
                                          "option_label": "Có nổi mẩn",
                                          "trigger_image_upload": "1"
                                        }
                                      ]
                                    }
                                    """))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value("1001"))
                    .andExpect(jsonPath("$.data.id").value("q-has-rash"));

            mockMvc.perform(put("/api/v1/templates/questions/q-has-rash")
                            .with(user(adminUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "question_text": "Câu hỏi cập nhật",
                                      "options": []
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));

            mockMvc.perform(delete("/api/v1/templates/questions/q-has-rash").with(user(doctorUser())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1000"));
        }

        @Test
        @DisplayName("[Unhappy Path] Missing required fields on POST /templates returns 400 (2001)")
        void createTemplate_missingRequiredFields_returns400() throws Exception {
            mockMvc.perform(post("/api/v1/templates")
                            .with(user(adminUser()))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("2001"));
        }
    }
}
