package com.example.drmayday.features.template.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.FormQuestion;
import com.example.drmayday.entity.FormQuestionOption;
import com.example.drmayday.entity.FormSection;
import com.example.drmayday.entity.FormTemplate;
import com.example.drmayday.features.template.dto.CreateQuestionRequest;
import com.example.drmayday.features.template.dto.CreateSectionRequest;
import com.example.drmayday.features.template.dto.CreateTemplateRequest;
import com.example.drmayday.features.template.dto.QuestionOptionRequest;
import com.example.drmayday.features.template.dto.TemplateQuestionResponse;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.dto.TemplateSectionResponse;
import com.example.drmayday.features.template.dto.UpdateQuestionRequest;
import com.example.drmayday.features.template.dto.UpdateSectionRequest;
import com.example.drmayday.features.template.dto.UpdateTemplateRequest;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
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

    @Nested
    @DisplayName("CRUD_TEMPLATES")
    class CrudTemplateTests {

        @Test
        @DisplayName("[Happy Path] getAllTemplates returns both active and inactive templates")
        void getAllTemplates_returnsAllTemplates() {
            FormTemplate active = sampleTemplate("tmpl-1", "MAN", true);
            FormTemplate inactive = sampleTemplate("tmpl-2", "CAP", false);

            when(formTemplateRepository.findAllByOrderByTemplateIdAsc()).thenReturn(List.of(active, inactive));
            when(formSectionRepository.findByTemplateIdInOrderByDisplayOrderAsc(anyCollection())).thenReturn(List.of());

            List<TemplateResponse> result = templateService.getAllTemplates();

            assertThat(result).hasSize(2);
            assertThat(result.get(0).getIsActive()).isTrue();
            assertThat(result.get(1).getIsActive()).isFalse();
            assertThat(result.get(1).getMedicalRecordType()).isEqualTo("CAP");
        }

        @Test
        @DisplayName("[Happy Path] createTemplate normalizes fields and accepts Slide boolean string '0'/'1'")
        void createTemplate_validRequest_savesAndReturnsResponse() {
            CreateTemplateRequest req = CreateTemplateRequest.builder()
                    .id("tmpl-custom-cap")
                    .name("Phiếu khám mới")
                    .description("Mô tả mẫu")
                    .version("2")
                    .medicalRecordType("cap")
                    .isActive("0")
                    .build();

            when(formTemplateRepository.existsById("tmpl-custom-cap")).thenReturn(false);
            when(formTemplateRepository.save(any(FormTemplate.class))).thenAnswer(inv -> inv.getArgument(0));

            TemplateResponse created = templateService.createTemplate(req);

            assertThat(created.getId()).isEqualTo("tmpl-custom-cap");
            assertThat(created.getMedicalRecordType()).isEqualTo("CAP");
            assertThat(created.getIsActive()).isFalse();
            assertThat(created.getVersion()).isEqualTo("2");
        }

        @Test
        @DisplayName("[Unhappy Path] createTemplate throws SLIDE_CONFLICT (1010) on duplicate id")
        void createTemplate_duplicateId_throwsConflict() {
            CreateTemplateRequest req = CreateTemplateRequest.builder()
                    .id("tmpl-urticaria-v1")
                    .name("Trùng mã")
                    .medicalRecordType("MAN")
                    .build();

            when(formTemplateRepository.existsById("tmpl-urticaria-v1")).thenReturn(true);

            AppException ex = assertThrows(AppException.class, () -> templateService.createTemplate(req));
            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.SLIDE_CONFLICT);
        }

        @Test
        @DisplayName("[Unhappy Path] createTemplate throws INVALID_PARAMETER_VALUE (2003) on invalid medical_record_type or boolean")
        void createTemplate_invalidTypeOrBoolean_throwsBadRequest() {
            CreateTemplateRequest badType = CreateTemplateRequest.builder()
                    .id("tmpl-bad")
                    .name("Test")
                    .medicalRecordType("OTHER")
                    .build();
            when(formTemplateRepository.existsById("tmpl-bad")).thenReturn(false);

            assertThat(assertThrows(AppException.class, () -> templateService.createTemplate(badType)).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_PARAMETER_VALUE);

            CreateTemplateRequest badBool = CreateTemplateRequest.builder()
                    .id("tmpl-bad-bool")
                    .name("Test")
                    .medicalRecordType("CAP")
                    .isActive("maybe")
                    .build();
            when(formTemplateRepository.existsById("tmpl-bad-bool")).thenReturn(false);

            assertThat(assertThrows(AppException.class, () -> templateService.createTemplate(badBool)).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_PARAMETER_VALUE);
        }

        @Test
        @DisplayName("[Happy Path] updateTemplate updates provided fields and preserves existing sections")
        void updateTemplate_valid_updatesFields() {
            FormTemplate existing = sampleTemplate("tmpl-1", "MAN", true);
            UpdateTemplateRequest req = UpdateTemplateRequest.builder()
                    .name("Tên mới")
                    .version("3")
                    .medicalRecordType("CAP")
                    .isActive("false")
                    .build();

            when(formTemplateRepository.findById("tmpl-1")).thenReturn(Optional.of(existing));
            when(formTemplateRepository.save(any(FormTemplate.class))).thenAnswer(inv -> inv.getArgument(0));
            when(formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc("tmpl-1")).thenReturn(List.of());

            TemplateResponse updated = templateService.updateTemplate("tmpl-1", req);

            assertThat(updated.getName()).isEqualTo("Tên mới");
            assertThat(updated.getVersion()).isEqualTo("3");
            assertThat(updated.getMedicalRecordType()).isEqualTo("CAP");
            assertThat(updated.getIsActive()).isFalse();
        }

        @Test
        @DisplayName("[Unhappy Path] deleteTemplate throws SLIDE_CONFLICT (1010) when referenced by medical records")
        void deleteTemplate_referencedByRecord_throwsConflict() {
            FormTemplate existing = sampleTemplate("tmpl-1", "MAN", true);
            when(formTemplateRepository.findById("tmpl-1")).thenReturn(Optional.of(existing));
            when(formTemplateRepository.existsMedicalRecordReference("tmpl-1")).thenReturn(true);

            AppException ex = assertThrows(AppException.class, () -> templateService.deleteTemplate("tmpl-1"));

            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.SLIDE_CONFLICT);
            verify(formTemplateRepository, never()).delete(any());
        }

        @Test
        @DisplayName("[Happy Path] deleteTemplate cascades options, questions, sections and deletes template")
        void deleteTemplate_unreferenced_cascadesAndDeletes() {
            FormTemplate existing = sampleTemplate("tmpl-1", "MAN", true);
            FormSection sec = sampleSection("sec-1", "tmpl-1", "patient", 1);
            FormQuestion q = sampleQuestion("q-1", "sec-1", "text", 1, null, null);

            when(formTemplateRepository.findById("tmpl-1")).thenReturn(Optional.of(existing));
            when(formTemplateRepository.existsMedicalRecordReference("tmpl-1")).thenReturn(false);
            when(formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc("tmpl-1")).thenReturn(List.of(sec));
            when(formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(anyCollection())).thenReturn(List.of(q));
            when(formQuestionRepository.existsAnswerReference(anyCollection())).thenReturn(false);
            when(formQuestionRepository.existsAnswerImageReference(anyCollection())).thenReturn(false);
            when(formQuestionRepository.findByParentQuestionIdIn(anyCollection())).thenReturn(List.of());

            templateService.deleteTemplate("tmpl-1");

            verify(formQuestionOptionRepository).deleteByQuestionIdIn(List.of("q-1"));
            verify(formQuestionRepository).deleteBySectionIdIn(List.of("sec-1"));
            verify(formSectionRepository).deleteByTemplateId("tmpl-1");
            verify(formTemplateRepository).delete(existing);
        }
    }

    @Nested
    @DisplayName("CRUD_SECTIONS_AND_QUESTIONS")
    class CrudSectionAndQuestionTests {

        @Test
        @DisplayName("[Happy Path] createSection and updateSection validate filled_by and flexible boolean")
        void createAndUpdateSection_valid_succeeds() {
            CreateSectionRequest createReq = CreateSectionRequest.builder()
                    .id("sec-new")
                    .title("Phần bác sĩ")
                    .filledBy("DOCTOR")
                    .order(2)
                    .isRequired("1")
                    .build();

            when(formTemplateRepository.existsById("tmpl-1")).thenReturn(true);
            when(formSectionRepository.existsById("sec-new")).thenReturn(false);
            when(formSectionRepository.save(any(FormSection.class))).thenAnswer(inv -> inv.getArgument(0));

            TemplateSectionResponse created = templateService.createSection("tmpl-1", createReq);
            assertThat(created.getId()).isEqualTo("sec-new");
            assertThat(created.getFilledBy()).isEqualTo("doctor");
            assertThat(created.getIsRequired()).isTrue();

            FormSection saved = sampleSection("sec-new", "tmpl-1", "doctor", 2);
            when(formSectionRepository.findById("sec-new")).thenReturn(Optional.of(saved));
            when(formQuestionRepository.findBySectionIdOrderByDisplayOrderAsc("sec-new")).thenReturn(List.of());

            TemplateSectionResponse updated = templateService.updateSection("sec-new", UpdateSectionRequest.builder()
                    .title("Phần chung")
                    .filledBy("patdoc")
                    .isRequired("0")
                    .order(3)
                    .build());

            assertThat(updated.getTitle()).isEqualTo("Phần chung");
            assertThat(updated.getFilledBy()).isEqualTo("patdoc");
            assertThat(updated.getIsRequired()).isFalse();
            assertThat(updated.getOrder()).isEqualTo(3);
        }

        @Test
        @DisplayName("[Unhappy Path] deleteSection throws SLIDE_CONFLICT (1010) when answers reference child question")
        void deleteSection_referencedByAnswers_throwsConflict() {
            FormSection sec = sampleSection("sec-1", "tmpl-1", "patient", 1);
            FormQuestion q = sampleQuestion("q-1", "sec-1", "text", 1, null, null);

            when(formSectionRepository.findById("sec-1")).thenReturn(Optional.of(sec));
            when(formQuestionRepository.findBySectionIdOrderByDisplayOrderAsc("sec-1")).thenReturn(List.of(q));
            when(formQuestionRepository.existsAnswerReference(List.of("q-1"))).thenReturn(true);

            AppException ex = assertThrows(AppException.class, () -> templateService.deleteSection("sec-1"));

            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.SLIDE_CONFLICT);
            verify(formSectionRepository, never()).delete(any());
        }

        @Test
        @DisplayName("[Happy Path] createQuestion persists options and serializes JSONB show_if_answer and condition_rules")
        void createQuestion_withOptionsAndRules_persistsAndParsesBack() {
            CreateQuestionRequest req = CreateQuestionRequest.builder()
                    .id("q-severity")
                    .questionText("Mức độ ngứa")
                    .questionType("radio")
                    .allowImage("1")
                    .isRequired(true)
                    .order(1)
                    .parentQuestionId("q-has-rash")
                    .showIfAnswer(List.of("yes", "unsure"))
                    .conditionRules(List.of(Map.of("question_id", "q-has-rash", "operator", "eq", "value", "yes")))
                    .maxImages(3)
                    .options(List.of(
                            QuestionOptionRequest.builder()
                                    .id("opt-mild")
                                    .optionValue("mild")
                                    .optionLabel("Nhẹ")
                                    .triggerImageUpload("0")
                                    .order(1)
                                    .build(),
                            QuestionOptionRequest.builder()
                                    .id("opt-severe")
                                    .optionValue("severe")
                                    .optionLabel("Nặng")
                                    .triggerImageUpload("1")
                                    .order(2)
                                    .build()
                    ))
                    .build();

            when(formSectionRepository.existsById("sec-1")).thenReturn(true);
            when(formQuestionRepository.existsById("q-severity")).thenReturn(false);
            when(formQuestionRepository.existsById("q-has-rash")).thenReturn(true);
            when(formQuestionRepository.save(any(FormQuestion.class))).thenAnswer(inv -> inv.getArgument(0));
            when(formQuestionOptionRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

            TemplateQuestionResponse created = templateService.createQuestion("sec-1", req);

            assertThat(created.getId()).isEqualTo("q-severity");
            assertThat(created.getAllowImage()).isTrue();
            assertThat(created.getIsRequired()).isTrue();
            assertThat(created.getShowIfAnswer()).isEqualTo(List.of("yes", "unsure"));
            assertThat(created.getConditionRules()).isInstanceOf(List.class);
            assertThat(created.getOptions()).hasSize(2);
            assertThat(created.getOptions().get(1).getTriggerImageUpload()).isTrue();
        }

        @Test
        @DisplayName("[Happy Path] updateQuestion replaces options only when options[] is provided")
        void updateQuestion_withOptions_replacesOptions() {
            FormQuestion existing = sampleQuestion("q-1", "sec-1", "radio", 1, null, null);
            when(formQuestionRepository.findById("q-1")).thenReturn(Optional.of(existing));
            when(formQuestionRepository.save(any(FormQuestion.class))).thenAnswer(inv -> inv.getArgument(0));
            when(formQuestionOptionRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

            UpdateQuestionRequest req = UpdateQuestionRequest.builder()
                    .questionText("Câu hỏi cập nhật")
                    .options(List.of(QuestionOptionRequest.builder()
                            .id("opt-new")
                            .optionValue("updated")
                            .optionLabel("Đã cập nhật")
                            .triggerImageUpload(true)
                            .order(1)
                            .build()))
                    .build();

            TemplateQuestionResponse updated = templateService.updateQuestion("q-1", req);

            assertThat(updated.getQuestionText()).isEqualTo("Câu hỏi cập nhật");
            assertThat(updated.getOptions()).hasSize(1);
            assertThat(updated.getOptions().get(0).getOptionValue()).isEqualTo("updated");
            verify(formQuestionOptionRepository).deleteByQuestionId("q-1");
            verify(formQuestionOptionRepository).flush();
        }

        @Test
        @DisplayName("[Unhappy Path] deleteQuestion blocks deletion if child question or answer references exist")
        void deleteQuestion_parentOrAnswerReferenced_throwsConflict() {
            FormQuestion qParent = sampleQuestion("q-parent", "sec-1", "radio", 1, null, null);
            when(formQuestionRepository.findById("q-parent")).thenReturn(Optional.of(qParent));
            when(formQuestionRepository.existsAnswerReference(List.of("q-parent"))).thenReturn(false);
            when(formQuestionRepository.existsAnswerImageReference(List.of("q-parent"))).thenReturn(false);
            when(formQuestionRepository.existsByParentQuestionId("q-parent")).thenReturn(true);

            AppException exParent = assertThrows(AppException.class,
                    () -> templateService.deleteQuestion("q-parent"));
            assertThat(exParent.getErrorCode()).isEqualTo(ErrorCode.SLIDE_CONFLICT);

            when(formQuestionRepository.existsAnswerReference(List.of("q-parent"))).thenReturn(true);
            AppException exAnswer = assertThrows(AppException.class,
                    () -> templateService.deleteQuestion("q-parent"));
            assertThat(exAnswer.getErrorCode()).isEqualTo(ErrorCode.SLIDE_CONFLICT);

            verify(formQuestionRepository, never()).delete(any());
        }
    }
}
