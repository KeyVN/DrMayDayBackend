package com.example.drmayday.features.template.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.FormQuestion;
import com.example.drmayday.entity.FormQuestionOption;
import com.example.drmayday.entity.FormSection;
import com.example.drmayday.entity.FormTemplate;
import com.example.drmayday.features.template.dto.TemplateQuestionResponse;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.dto.TemplateSectionResponse;
import com.example.drmayday.repository.FormQuestionOptionRepository;
import com.example.drmayday.repository.FormQuestionRepository;
import com.example.drmayday.repository.FormSectionRepository;
import com.example.drmayday.repository.FormTemplateRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TemplateServiceImplTest {

    @Mock
    private FormTemplateRepository formTemplateRepository;
    @Mock
    private FormSectionRepository formSectionRepository;
    @Mock
    private FormQuestionRepository formQuestionRepository;
    @Mock
    private FormQuestionOptionRepository formQuestionOptionRepository;

    @InjectMocks
    private TemplateServiceImpl templateService;

    private static FormTemplate sampleTemplate(String id, String type, boolean active) {
        OffsetDateTime now = OffsetDateTime.now();
        return FormTemplate.builder()
                .templateId(id)
                .name("Phiếu khám " + id)
                .description("Mô tả " + id)
                .version("1")
                .medicalRecordType(type)
                .active(active)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private static FormSection sampleSection(String id, String templateId, String filledBy, int order) {
        OffsetDateTime now = OffsetDateTime.now();
        return FormSection.builder()
                .sectionId(id)
                .templateId(templateId)
                .title("Section " + id)
                .description("Desc " + id)
                .filledBy(filledBy)
                .displayOrder(order)
                .required(true)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private static FormQuestion sampleQuestion(String id, String sectionId, String type, int order,
                                               String showIfAnswer, String conditionRules) {
        OffsetDateTime now = OffsetDateTime.now();
        return FormQuestion.builder()
                .questionId(id)
                .sectionId(sectionId)
                .questionText("Question " + id)
                .questionType(type)
                .allowImage("radio".equals(type))
                .required(true)
                .displayOrder(order)
                .placeholder("Hint " + id)
                .helpText("Help " + id)
                .parentQuestionId(showIfAnswer != null ? "q-parent" : null)
                .showIfAnswer(showIfAnswer)
                .conditionRules(conditionRules)
                .maxImages("radio".equals(type) ? 2 : null)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private static FormQuestionOption sampleOption(String id, String questionId, String value, String label,
                                                   boolean triggerImage, int order) {
        return FormQuestionOption.builder()
                .optionId(id)
                .questionId(questionId)
                .optionValue(value)
                .optionLabel(label)
                .triggerImageUpload(triggerImage)
                .displayOrder(order)
                .build();
    }

    @Nested
    @DisplayName("GET_TEMPLATES")
    class GetTemplatesTests {

        @Test
        @DisplayName("[Happy Path] Batch-loads 4-tier active templates without N+1 queries and preserves order")
        void getTemplates_activeTemplates_buildsFourTierTreeWithoutNPlusOne() {
            FormTemplate tmpl1 = sampleTemplate("tmpl-urticaria-acute-v1", "CAP", true);
            FormTemplate tmpl2 = sampleTemplate("tmpl-urticaria-v1", "MAN", true);
            FormSection sec1 = sampleSection("sec-1", "tmpl-urticaria-acute-v1", "patient", 1);
            FormSection sec2 = sampleSection("sec-2", "tmpl-urticaria-v1", "doctor", 1);
            FormQuestion q1 = sampleQuestion("q-1", "sec-1", "radio", 1, null, null);
            FormQuestion q2 = sampleQuestion("q-2", "sec-2", "text", 1, null, null);
            FormQuestionOption opt1 = sampleOption("opt-1", "q-1", "yes", "Có", true, 1);
            FormQuestionOption opt2 = sampleOption("opt-2", "q-1", "no", "Không", false, 2);

            when(formTemplateRepository.findByActiveTrueOrderByTemplateIdAsc())
                    .thenReturn(List.of(tmpl1, tmpl2));
            when(formSectionRepository.findByTemplateIdInOrderByDisplayOrderAsc(anyCollection()))
                    .thenReturn(List.of(sec1, sec2));
            when(formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(anyCollection()))
                    .thenReturn(List.of(q1, q2));
            when(formQuestionOptionRepository.findByQuestionIdInOrderByDisplayOrderAsc(anyCollection()))
                    .thenReturn(List.of(opt1, opt2));

            List<TemplateResponse> result = templateService.getTemplates();

            assertThat(result).hasSize(2);
            assertThat(result.get(0).getId()).isEqualTo("tmpl-urticaria-acute-v1");
            assertThat(result.get(0).getSections()).hasSize(1);
            assertThat(result.get(0).getSections().get(0).getQuestions()).hasSize(1);
            assertThat(result.get(0).getSections().get(0).getQuestions().get(0).getOptions())
                    .extracting("id")
                    .containsExactly("opt-1", "opt-2");

            assertThat(result.get(1).getId()).isEqualTo("tmpl-urticaria-v1");
            assertThat(result.get(1).getSections().get(0).getQuestions().get(0).getOptions()).isEmpty();

            verify(formSectionRepository, times(1)).findByTemplateIdInOrderByDisplayOrderAsc(anyCollection());
            verify(formQuestionRepository, times(1)).findBySectionIdInOrderByDisplayOrderAsc(anyCollection());
            verify(formQuestionOptionRepository, times(1)).findByQuestionIdInOrderByDisplayOrderAsc(anyCollection());
            verify(formSectionRepository, never()).findByTemplateIdOrderByDisplayOrderAsc(org.mockito.ArgumentMatchers.anyString());
        }

        @Test
        @DisplayName("[Alternate Path] Returns empty list without querying child tables when no active templates exist")
        void getTemplates_noneActive_returnsEmptyAndSkipsChildQueries() {
            when(formTemplateRepository.findByActiveTrueOrderByTemplateIdAsc()).thenReturn(List.of());

            List<TemplateResponse> result = templateService.getTemplates();

            assertThat(result).isEmpty();
            verifyNoInteractions(formSectionRepository, formQuestionRepository, formQuestionOptionRepository);
        }
    }

    @Nested
    @DisplayName("GET_TEMPLATE_BY_ID")
    class GetTemplateByIdTests {

        @Test
        @DisplayName("[Happy Path] Parses JSONB show_if_answer (String and List) and condition_rules (Array and Object)")
        void getTemplateById_parsesJsonbFieldsAndBuildsTree() {
            FormTemplate tmpl = sampleTemplate("tmpl-urticaria-v1", "MAN", true);
            FormSection sec = sampleSection("sec-patient-1", "tmpl-urticaria-v1", "patient", 1);
            FormQuestion qStringShowIf = sampleQuestion(
                    "q-rash-severity", "sec-patient-1", "radio", 1,
                    "\"yes\"",
                    "[{\"question_id\":\"q-has-rash\",\"operator\":\"eq\",\"value\":\"yes\"}]");
            FormQuestion qArrayShowIf = sampleQuestion(
                    "q-rash-note", "sec-patient-1", "text", 2,
                    "[\"moderate\",\"severe\"]",
                    "{\"question_id\":\"q-rash-severity\",\"operator\":\"in\",\"value\":[\"moderate\",\"severe\"]}");
            FormQuestion qPlainShowIf = sampleQuestion(
                    "q-plain", "sec-patient-1", "text", 3,
                    "yes",
                    null);

            when(formTemplateRepository.findById("tmpl-urticaria-v1")).thenReturn(Optional.of(tmpl));
            when(formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc("tmpl-urticaria-v1"))
                    .thenReturn(List.of(sec));
            when(formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(anyCollection()))
                    .thenReturn(List.of(qStringShowIf, qArrayShowIf, qPlainShowIf));
            when(formQuestionOptionRepository.findByQuestionIdInOrderByDisplayOrderAsc(anyCollection()))
                    .thenReturn(List.of());

            TemplateResponse response = templateService.getTemplateById("tmpl-urticaria-v1");

            assertThat(response.getId()).isEqualTo("tmpl-urticaria-v1");
            assertThat(response.getIsActive()).isTrue();
            List<TemplateQuestionResponse> questions = response.getSections().get(0).getQuestions();
            assertThat(questions).hasSize(3);

            assertThat(questions.get(0).getShowIfAnswer()).isEqualTo("yes");
            assertThat(questions.get(0).getConditionRules()).isInstanceOf(List.class);
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> rulesList = (List<Map<String, Object>>) questions.get(0).getConditionRules();
            assertThat(rulesList.get(0)).containsEntry("question_id", "q-has-rash").containsEntry("operator", "eq");

            assertThat(questions.get(1).getShowIfAnswer()).isEqualTo(List.of("moderate", "severe"));
            assertThat(questions.get(1).getConditionRules()).isInstanceOf(Map.class);
            @SuppressWarnings("unchecked")
            Map<String, Object> rulesMap = (Map<String, Object>) questions.get(1).getConditionRules();
            assertThat(rulesMap).containsEntry("operator", "in");

            assertThat(questions.get(2).getShowIfAnswer()).isEqualTo("yes");
            assertThat(questions.get(2).getConditionRules()).isNull();
        }

        @Test
        @DisplayName("[Unhappy Path] Throws SLIDE_NOT_FOUND (9994) when template does not exist")
        void getTemplateById_missing_throwsSlideNotFound() {
            when(formTemplateRepository.findById("missing-id")).thenReturn(Optional.empty());

            AppException ex = assertThrows(AppException.class,
                    () -> templateService.getTemplateById("missing-id"));

            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.SLIDE_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("GET_SECTIONS_AND_QUESTIONS")
    class GetSectionsAndQuestionsTests {

        @Test
        @DisplayName("[Happy Path] Returns sorted sections with nested questions and options for existing template")
        void getSectionsByTemplateId_validTemplate_returnsSections() {
            FormSection sec1 = sampleSection("sec-1", "tmpl-1", "patient", 1);
            FormSection sec2 = sampleSection("sec-2", "tmpl-1", "doctor", 2);
            FormQuestion q1 = sampleQuestion("q-1", "sec-1", "text", 1, null, null);

            when(formTemplateRepository.existsById("tmpl-1")).thenReturn(true);
            when(formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc("tmpl-1"))
                    .thenReturn(List.of(sec1, sec2));
            when(formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(anyCollection()))
                    .thenReturn(List.of(q1));
            when(formQuestionOptionRepository.findByQuestionIdInOrderByDisplayOrderAsc(anyCollection()))
                    .thenReturn(List.of());

            List<TemplateSectionResponse> sections = templateService.getSectionsByTemplateId("tmpl-1");

            assertThat(sections).hasSize(2);
            assertThat(sections.get(0).getQuestions()).hasSize(1);
            assertThat(sections.get(1).getQuestions()).isEmpty();
        }

        @Test
        @DisplayName("[Unhappy Path] Throws SLIDE_NOT_FOUND (9994) when template or section is missing")
        void getSectionsOrQuestions_missingParent_throwsSlideNotFound() {
            when(formTemplateRepository.existsById("unknown-tmpl")).thenReturn(false);
            when(formSectionRepository.existsById("unknown-sec")).thenReturn(false);

            assertThat(assertThrows(AppException.class,
                    () -> templateService.getSectionsByTemplateId("unknown-tmpl")).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_NOT_FOUND);
            assertThat(assertThrows(AppException.class,
                    () -> templateService.getQuestionsBySectionId("unknown-sec")).getErrorCode())
                    .isEqualTo(ErrorCode.SLIDE_NOT_FOUND);
        }

        @Test
        @DisplayName("[Happy Path] Returns ordered questions with options for existing section")
        void getQuestionsBySectionId_validSection_returnsQuestions() {
            FormQuestion q1 = sampleQuestion("q-1", "sec-1", "radio", 1, null, null);
            FormQuestionOption opt = sampleOption("opt-1", "q-1", "yes", "Có", true, 1);

            when(formSectionRepository.existsById("sec-1")).thenReturn(true);
            when(formQuestionRepository.findBySectionIdOrderByDisplayOrderAsc("sec-1"))
                    .thenReturn(List.of(q1));
            when(formQuestionOptionRepository.findByQuestionIdInOrderByDisplayOrderAsc(anyCollection()))
                    .thenReturn(List.of(opt));

            List<TemplateQuestionResponse> questions = templateService.getQuestionsBySectionId("sec-1");

            assertThat(questions).hasSize(1);
            assertThat(questions.get(0).getOptions()).hasSize(1);
            assertThat(questions.get(0).getOptions().get(0).getTriggerImageUpload()).isTrue();
        }
    }
}
