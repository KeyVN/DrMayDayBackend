package com.example.drmayday.features.template.controller;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.common.exception.GlobalExceptionHandler;
import com.example.drmayday.common.security.UserPrincipal;
import com.example.drmayday.features.template.dto.TemplateOptionResponse;
import com.example.drmayday.features.template.dto.TemplateQuestionResponse;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.dto.TemplateSectionResponse;
import com.example.drmayday.features.template.service.TemplateService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
}
