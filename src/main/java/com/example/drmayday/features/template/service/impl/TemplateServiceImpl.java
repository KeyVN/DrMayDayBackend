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
import com.example.drmayday.features.template.dto.TemplateOptionResponse;
import com.example.drmayday.features.template.dto.TemplateQuestionResponse;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.dto.TemplateSectionResponse;
import com.example.drmayday.features.template.dto.UpdateQuestionRequest;
import com.example.drmayday.features.template.dto.UpdateSectionRequest;
import com.example.drmayday.features.template.dto.UpdateTemplateRequest;
import com.example.drmayday.features.template.service.TemplateService;
import com.example.drmayday.repository.FormQuestionOptionRepository;
import com.example.drmayday.repository.FormQuestionRepository;
import com.example.drmayday.repository.FormSectionRepository;
import com.example.drmayday.repository.FormTemplateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class TemplateServiceImpl implements TemplateService {

    private static final Logger log = LoggerFactory.getLogger(TemplateServiceImpl.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private static final Set<String> VALID_RECORD_TYPES = Set.of("CAP", "MAN");
    private static final Set<String> VALID_FILLED_BY = Set.of("patient", "doctor", "patdoc");
    private static final Set<String> VALID_QUESTION_TYPES = Set.of(
            "text", "number", "date", "radio", "checkbox", "image_upload");

    private static final Comparator<FormSection> SECTION_COMPARATOR = Comparator
            .comparing(FormSection::getDisplayOrder, Comparator.nullsLast(Integer::compareTo))
            .thenComparing(FormSection::getSectionId, Comparator.nullsLast(String::compareTo));

    private static final Comparator<FormQuestion> QUESTION_COMPARATOR = Comparator
            .comparing(FormQuestion::getDisplayOrder, Comparator.nullsLast(Integer::compareTo))
            .thenComparing(FormQuestion::getQuestionId, Comparator.nullsLast(String::compareTo));

    private static final Comparator<FormQuestionOption> OPTION_COMPARATOR = Comparator
            .comparing(FormQuestionOption::getDisplayOrder, Comparator.nullsLast(Integer::compareTo))
            .thenComparing(FormQuestionOption::getOptionId, Comparator.nullsLast(String::compareTo));

    private final FormTemplateRepository formTemplateRepository;
    private final FormSectionRepository formSectionRepository;
    private final FormQuestionRepository formQuestionRepository;
    private final FormQuestionOptionRepository formQuestionOptionRepository;

    public TemplateServiceImpl(FormTemplateRepository formTemplateRepository,
                               FormSectionRepository formSectionRepository,
                               FormQuestionRepository formQuestionRepository,
                               FormQuestionOptionRepository formQuestionOptionRepository) {
        this.formTemplateRepository = formTemplateRepository;
        this.formSectionRepository = formSectionRepository;
        this.formQuestionRepository = formQuestionRepository;
        this.formQuestionOptionRepository = formQuestionOptionRepository;
    }

    @Override
    public List<TemplateResponse> getTemplates() {
        return buildTemplateResponses(formTemplateRepository.findByActiveTrueOrderByTemplateIdAsc());
    }

    @Override
    public List<TemplateResponse> getAllTemplates() {
        return buildTemplateResponses(formTemplateRepository.findAllByOrderByTemplateIdAsc());
    }

    @Override
    public TemplateResponse getTemplateById(String templateId) {
        String normalizedId = requireNonBlankId(templateId, "biểu mẫu");
        FormTemplate template = formTemplateRepository.findById(normalizedId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy biểu mẫu: " + normalizedId));

        List<FormSection> sections = formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc(normalizedId);
        List<TemplateSectionResponse> sectionResponses = buildSectionResponses(sections);
        return toTemplateResponse(template, sectionResponses);
    }

    @Override
    public List<TemplateSectionResponse> getSectionsByTemplateId(String templateId) {
        if (templateId == null || templateId.isBlank() || !formTemplateRepository.existsById(templateId.trim())) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND, "Không tìm thấy biểu mẫu: " + templateId);
        }
        List<FormSection> sections = formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc(templateId.trim());
        return buildSectionResponses(sections);
    }

    @Override
    public List<TemplateQuestionResponse> getQuestionsBySectionId(String sectionId) {
        if (sectionId == null || sectionId.isBlank() || !formSectionRepository.existsById(sectionId.trim())) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND, "Không tìm thấy phần biểu mẫu: " + sectionId);
        }
        List<FormQuestion> questions = formQuestionRepository.findBySectionIdOrderByDisplayOrderAsc(sectionId.trim());
        return buildQuestionResponses(questions);
    }

    @Override
    @Transactional
    public TemplateResponse createTemplate(CreateTemplateRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }

        String templateId = resolveOrGenerateId(request.getId(), "tmpl-", "id");
        if (formTemplateRepository.existsById(templateId)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, "Mã biểu mẫu đã tồn tại: " + templateId);
        }

        String name = normalizeRequiredText(request.getName(), "name", 255);
        String version = (request.getVersion() == null || request.getVersion().isBlank())
                ? "1"
                : normalizeRequiredText(request.getVersion(), "version", 50);
        String medicalRecordType = parseMedicalRecordType(request.getMedicalRecordType());
        boolean isActive = parseFlexibleBoolean(request.getIsActive(), "is_active", true);

        FormTemplate entity = FormTemplate.builder()
                .templateId(templateId)
                .name(name)
                .description(trimToNullPreserveBlank(request.getDescription()))
                .version(version)
                .medicalRecordType(medicalRecordType)
                .active(isActive)
                .build();

        FormTemplate saved = formTemplateRepository.save(entity);
        return toTemplateResponse(saved, List.of());
    }

    @Override
    @Transactional
    public TemplateResponse updateTemplate(String templateId, UpdateTemplateRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        String normalizedId = requireNonBlankId(templateId, "biểu mẫu");
        FormTemplate template = formTemplateRepository.findById(normalizedId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy biểu mẫu: " + normalizedId));

        if (request.getName() != null) {
            template.setName(normalizeRequiredText(request.getName(), "name", 255));
        }
        if (request.getDescription() != null) {
            template.setDescription(trimToNullPreserveBlank(request.getDescription()));
        }
        if (request.getVersion() != null) {
            template.setVersion(normalizeRequiredText(request.getVersion(), "version", 50));
        }
        if (request.getMedicalRecordType() != null) {
            template.setMedicalRecordType(parseMedicalRecordType(request.getMedicalRecordType()));
        }
        if (request.getIsActive() != null) {
            template.setActive(parseFlexibleBoolean(request.getIsActive(), "is_active", true));
        }

        FormTemplate saved = formTemplateRepository.save(template);
        List<FormSection> sections = formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc(normalizedId);
        return toTemplateResponse(saved, buildSectionResponses(sections));
    }

    @Override
    @Transactional
    public void deleteTemplate(String templateId) {
        String normalizedId = requireNonBlankId(templateId, "biểu mẫu");
        FormTemplate template = formTemplateRepository.findById(normalizedId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy biểu mẫu: " + normalizedId));

        if (formTemplateRepository.existsMedicalRecordReference(normalizedId)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Không thể xóa biểu mẫu vì đã có hồ sơ bệnh án tham chiếu");
        }

        List<FormSection> sections = formSectionRepository.findByTemplateIdOrderByDisplayOrderAsc(normalizedId);
        if (!sections.isEmpty()) {
            List<String> sectionIds = sections.stream().map(FormSection::getSectionId).toList();
            List<FormQuestion> questions = formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(sectionIds);
            if (!questions.isEmpty()) {
                deleteQuestionsSafely(questions, "biểu mẫu");
                formQuestionRepository.deleteBySectionIdIn(sectionIds);
                formQuestionRepository.flush();
            }
            formSectionRepository.deleteByTemplateId(normalizedId);
            formSectionRepository.flush();
        }

        formTemplateRepository.delete(template);
    }

    @Override
    @Transactional
    public TemplateSectionResponse createSection(String templateId, CreateSectionRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        String normalizedTemplateId = requireNonBlankId(templateId, "biểu mẫu");
        if (!formTemplateRepository.existsById(normalizedTemplateId)) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND,
                    "Không tìm thấy biểu mẫu: " + normalizedTemplateId);
        }

        String sectionId = resolveOrGenerateId(request.getId(), "sec-", "id");
        if (formSectionRepository.existsById(sectionId)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, "Mã phần biểu mẫu đã tồn tại: " + sectionId);
        }

        String title = normalizeRequiredText(request.getTitle(), "title", 255);
        String filledBy = parseFilledBy(request.getFilledBy());
        int order = validateOrder(request.getOrder(), 1);
        boolean isRequired = parseFlexibleBoolean(request.getIsRequired(), "is_required", false);

        FormSection entity = FormSection.builder()
                .sectionId(sectionId)
                .templateId(normalizedTemplateId)
                .title(title)
                .description(trimToNullPreserveBlank(request.getDescription()))
                .filledBy(filledBy)
                .displayOrder(order)
                .required(isRequired)
                .build();

        FormSection saved = formSectionRepository.save(entity);
        return toSectionResponse(saved, List.of());
    }

    @Override
    @Transactional
    public TemplateSectionResponse updateSection(String sectionId, UpdateSectionRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        String normalizedId = requireNonBlankId(sectionId, "phần biểu mẫu");
        FormSection section = formSectionRepository.findById(normalizedId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy phần biểu mẫu: " + normalizedId));

        if (request.getTitle() != null) {
            section.setTitle(normalizeRequiredText(request.getTitle(), "title", 255));
        }
        if (request.getDescription() != null) {
            section.setDescription(trimToNullPreserveBlank(request.getDescription()));
        }
        if (request.getFilledBy() != null) {
            section.setFilledBy(parseFilledBy(request.getFilledBy()));
        }
        if (request.getOrder() != null) {
            section.setDisplayOrder(validateOrder(request.getOrder(), section.getDisplayOrder()));
        }
        if (request.getIsRequired() != null) {
            section.setRequired(parseFlexibleBoolean(request.getIsRequired(), "is_required", false));
        }

        FormSection saved = formSectionRepository.save(section);
        List<FormQuestion> questions = formQuestionRepository.findBySectionIdOrderByDisplayOrderAsc(normalizedId);
        return toSectionResponse(saved, buildQuestionResponses(questions));
    }

    @Override
    @Transactional
    public void deleteSection(String sectionId) {
        String normalizedId = requireNonBlankId(sectionId, "phần biểu mẫu");
        FormSection section = formSectionRepository.findById(normalizedId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy phần biểu mẫu: " + normalizedId));

        List<FormQuestion> questions = formQuestionRepository.findBySectionIdOrderByDisplayOrderAsc(normalizedId);
        if (!questions.isEmpty()) {
            deleteQuestionsSafely(questions, "phần biểu mẫu");
            formQuestionRepository.deleteBySectionId(normalizedId);
            formQuestionRepository.flush();
        }

        formSectionRepository.delete(section);
    }

    @Override
    @Transactional
    public TemplateQuestionResponse createQuestion(String sectionId, CreateQuestionRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        String normalizedSectionId = requireNonBlankId(sectionId, "phần biểu mẫu");
        if (!formSectionRepository.existsById(normalizedSectionId)) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND,
                    "Không tìm thấy phần biểu mẫu: " + normalizedSectionId);
        }

        String questionId = resolveOrGenerateId(request.getId(), "q-", "id");
        if (formQuestionRepository.existsById(questionId)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT, "Mã câu hỏi đã tồn tại: " + questionId);
        }

        String questionText = normalizeRequiredText(request.getQuestionText(), "question_text", 5000);
        String questionType = parseQuestionType(request.getQuestionType());
        boolean allowImage = parseFlexibleBoolean(request.getAllowImage(), "allow_image", false);
        boolean isRequired = parseFlexibleBoolean(request.getIsRequired(), "is_required", false);
        int order = validateOrder(request.getOrder(), 1);
        validateMaxImages(request.getMaxImages());
        String parentQuestionId = resolveParentQuestionId(request.getParentQuestionId(), questionId);

        FormQuestion entity = FormQuestion.builder()
                .questionId(questionId)
                .sectionId(normalizedSectionId)
                .questionText(questionText)
                .questionType(questionType)
                .allowImage(allowImage)
                .required(isRequired)
                .displayOrder(order)
                .placeholder(normalizeOptionalText(request.getPlaceholder(), "placeholder", 255))
                .helpText(trimToNullPreserveBlank(request.getHelpText()))
                .parentQuestionId(parentQuestionId)
                .showIfAnswer(serializeShowIfAnswer(request.getShowIfAnswer()))
                .conditionRules(serializeConditionRules(request.getConditionRules()))
                .maxImages(request.getMaxImages())
                .build();

        FormQuestion savedQuestion = formQuestionRepository.save(entity);
        List<FormQuestionOption> savedOptions = List.of();
        if (request.getOptions() != null && !request.getOptions().isEmpty()) {
            List<FormQuestionOption> options = buildOptionEntities(questionId, request.getOptions());
            savedOptions = formQuestionOptionRepository.saveAll(options);
        }

        return toQuestionResponse(savedQuestion, toSortedOptionResponses(savedOptions));
    }

    @Override
    @Transactional
    public TemplateQuestionResponse updateQuestion(String questionId, UpdateQuestionRequest request) {
        if (request == null) {
            throw new AppException(ErrorCode.MISSING_REQUIRED_PARAMETER);
        }
        String normalizedId = requireNonBlankId(questionId, "câu hỏi");
        FormQuestion question = formQuestionRepository.findById(normalizedId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy câu hỏi: " + normalizedId));

        if (request.getQuestionText() != null) {
            question.setQuestionText(normalizeRequiredText(request.getQuestionText(), "question_text", 5000));
        }
        if (request.getQuestionType() != null) {
            question.setQuestionType(parseQuestionType(request.getQuestionType()));
        }
        if (request.getAllowImage() != null) {
            question.setAllowImage(parseFlexibleBoolean(request.getAllowImage(), "allow_image", false));
        }
        if (request.getIsRequired() != null) {
            question.setRequired(parseFlexibleBoolean(request.getIsRequired(), "is_required", false));
        }
        if (request.getOrder() != null) {
            question.setDisplayOrder(validateOrder(request.getOrder(), question.getDisplayOrder()));
        }
        if (request.getPlaceholder() != null) {
            question.setPlaceholder(normalizeOptionalText(request.getPlaceholder(), "placeholder", 255));
        }
        if (request.getHelpText() != null) {
            question.setHelpText(trimToNullPreserveBlank(request.getHelpText()));
        }
        if (request.getParentQuestionId() != null) {
            question.setParentQuestionId(resolveParentQuestionId(request.getParentQuestionId(), normalizedId));
        }
        if (request.getShowIfAnswer() != null) {
            question.setShowIfAnswer(serializeShowIfAnswer(request.getShowIfAnswer()));
        }
        if (request.getConditionRules() != null) {
            question.setConditionRules(serializeConditionRules(request.getConditionRules()));
        }
        if (request.getMaxImages() != null) {
            validateMaxImages(request.getMaxImages());
            question.setMaxImages(request.getMaxImages());
        }

        FormQuestion savedQuestion = formQuestionRepository.save(question);

        List<FormQuestionOption> currentOptions;
        if (request.getOptions() != null) {
            formQuestionOptionRepository.deleteByQuestionId(normalizedId);
            formQuestionOptionRepository.flush();
            if (request.getOptions().isEmpty()) {
                currentOptions = List.of();
            } else {
                List<FormQuestionOption> newOptions = buildOptionEntities(normalizedId, request.getOptions());
                currentOptions = formQuestionOptionRepository.saveAll(newOptions);
            }
        } else {
            currentOptions = formQuestionOptionRepository.findByQuestionIdOrderByDisplayOrderAsc(normalizedId);
        }

        return toQuestionResponse(savedQuestion, toSortedOptionResponses(currentOptions));
    }

    @Override
    @Transactional
    public void deleteQuestion(String questionId) {
        String normalizedId = requireNonBlankId(questionId, "câu hỏi");
        FormQuestion question = formQuestionRepository.findById(normalizedId)
                .orElseThrow(() -> new AppException(ErrorCode.SLIDE_NOT_FOUND,
                        "Không tìm thấy câu hỏi: " + normalizedId));

        if (formQuestionRepository.existsAnswerReference(List.of(normalizedId))
                || formQuestionRepository.existsAnswerImageReference(List.of(normalizedId))) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Không thể xóa câu hỏi vì đã có dữ liệu bệnh án hoặc ảnh tham chiếu");
        }
        if (formQuestionRepository.existsByParentQuestionId(normalizedId)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Không thể xóa câu hỏi vì vẫn còn câu hỏi con phụ thuộc");
        }

        formQuestionOptionRepository.deleteByQuestionId(normalizedId);
        formQuestionOptionRepository.flush();
        formQuestionRepository.delete(question);
    }

    private void deleteQuestionsSafely(List<FormQuestion> questions, String containerLabel) {
        List<String> questionIds = questions.stream().map(FormQuestion::getQuestionId).toList();
        Set<String> questionIdSet = new HashSet<>(questionIds);

        if (formQuestionRepository.existsAnswerReference(questionIds)
                || formQuestionRepository.existsAnswerImageReference(questionIds)) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Không thể xóa " + containerLabel + " vì đã có dữ liệu bệnh án hoặc ảnh tham chiếu");
        }

        List<FormQuestion> dependentChildren = formQuestionRepository.findByParentQuestionIdIn(questionIds);
        boolean hasExternalChild = dependentChildren != null && dependentChildren.stream()
                .anyMatch(child -> !questionIdSet.contains(child.getQuestionId()));
        if (hasExternalChild) {
            throw new AppException(ErrorCode.SLIDE_CONFLICT,
                    "Không thể xóa " + containerLabel + " vì có câu hỏi ở phần khác đang phụ thuộc");
        }

        formQuestionOptionRepository.deleteByQuestionIdIn(questionIds);
        formQuestionOptionRepository.flush();

        List<FormQuestion> questionsWithParents = questions.stream()
                .filter(q -> q.getParentQuestionId() != null)
                .toList();
        if (!questionsWithParents.isEmpty()) {
            questionsWithParents.forEach(q -> q.setParentQuestionId(null));
            formQuestionRepository.saveAll(questionsWithParents);
            formQuestionRepository.flush();
        }
    }

    private List<TemplateResponse> buildTemplateResponses(List<FormTemplate> templates) {
        if (templates == null || templates.isEmpty()) {
            return List.of();
        }

        List<String> templateIds = templates.stream()
                .map(FormTemplate::getTemplateId)
                .toList();

        List<FormSection> allSections = formSectionRepository.findByTemplateIdInOrderByDisplayOrderAsc(templateIds);
        Map<String, List<TemplateSectionResponse>> sectionsByTemplateId = buildSectionsByTemplateId(allSections);

        return templates.stream()
                .map(template -> toTemplateResponse(
                        template,
                        sectionsByTemplateId.getOrDefault(template.getTemplateId(), List.of())))
                .toList();
    }

    private Map<String, List<TemplateSectionResponse>> buildSectionsByTemplateId(List<FormSection> sections) {
        List<TemplateSectionResponse> sectionResponses = buildSectionResponses(sections);
        Map<String, List<TemplateSectionResponse>> grouped = new LinkedHashMap<>();
        for (TemplateSectionResponse section : sectionResponses) {
            grouped.computeIfAbsent(section.getTemplateId(), ignored -> new ArrayList<>()).add(section);
        }
        return grouped;
    }

    private List<TemplateSectionResponse> buildSectionResponses(List<FormSection> sections) {
        if (sections == null || sections.isEmpty()) {
            return List.of();
        }

        List<FormSection> orderedSections = sections.stream()
                .sorted(SECTION_COMPARATOR)
                .toList();

        List<String> sectionIds = orderedSections.stream()
                .map(FormSection::getSectionId)
                .toList();

        List<FormQuestion> allQuestions = formQuestionRepository.findBySectionIdInOrderByDisplayOrderAsc(sectionIds);
        Map<String, List<TemplateQuestionResponse>> questionsBySectionId = buildQuestionsBySectionId(allQuestions);

        return orderedSections.stream()
                .map(section -> toSectionResponse(
                        section,
                        questionsBySectionId.getOrDefault(section.getSectionId(), List.of())))
                .toList();
    }

    private Map<String, List<TemplateQuestionResponse>> buildQuestionsBySectionId(List<FormQuestion> questions) {
        List<TemplateQuestionResponse> questionResponses = buildQuestionResponses(questions);
        Map<String, List<TemplateQuestionResponse>> grouped = new LinkedHashMap<>();
        for (TemplateQuestionResponse question : questionResponses) {
            grouped.computeIfAbsent(question.getSectionId(), ignored -> new ArrayList<>()).add(question);
        }
        return grouped;
    }

    private List<TemplateQuestionResponse> buildQuestionResponses(List<FormQuestion> questions) {
        if (questions == null || questions.isEmpty()) {
            return List.of();
        }

        List<FormQuestion> orderedQuestions = questions.stream()
                .sorted(QUESTION_COMPARATOR)
                .toList();

        List<String> questionIds = orderedQuestions.stream()
                .map(FormQuestion::getQuestionId)
                .toList();

        Map<String, List<TemplateOptionResponse>> optionsByQuestionId = formQuestionOptionRepository
                .findByQuestionIdInOrderByDisplayOrderAsc(questionIds)
                .stream()
                .sorted(OPTION_COMPARATOR)
                .collect(Collectors.groupingBy(
                        FormQuestionOption::getQuestionId,
                        LinkedHashMap::new,
                        Collectors.mapping(this::toOptionResponse, Collectors.toList())));

        return orderedQuestions.stream()
                .map(question -> toQuestionResponse(
                        question,
                        optionsByQuestionId.getOrDefault(question.getQuestionId(), List.of())))
                .toList();
    }

    private TemplateResponse toTemplateResponse(FormTemplate template, List<TemplateSectionResponse> sections) {
        return TemplateResponse.builder()
                .id(template.getTemplateId())
                .name(template.getName())
                .description(template.getDescription())
                .version(template.getVersion())
                .medicalRecordType(template.getMedicalRecordType())
                .isActive(Boolean.TRUE.equals(template.getActive()))
                .sections(sections)
                .build();
    }

    private TemplateSectionResponse toSectionResponse(FormSection section, List<TemplateQuestionResponse> questions) {
        return TemplateSectionResponse.builder()
                .id(section.getSectionId())
                .templateId(section.getTemplateId())
                .title(section.getTitle())
                .description(section.getDescription())
                .filledBy(section.getFilledBy())
                .order(section.getDisplayOrder())
                .isRequired(Boolean.TRUE.equals(section.getRequired()))
                .questions(questions)
                .build();
    }

    private TemplateQuestionResponse toQuestionResponse(FormQuestion question, List<TemplateOptionResponse> options) {
        return TemplateQuestionResponse.builder()
                .id(question.getQuestionId())
                .sectionId(question.getSectionId())
                .questionText(question.getQuestionText())
                .questionType(question.getQuestionType())
                .allowImage(Boolean.TRUE.equals(question.getAllowImage()))
                .isRequired(Boolean.TRUE.equals(question.getRequired()))
                .order(question.getDisplayOrder())
                .placeholder(question.getPlaceholder())
                .helpText(question.getHelpText())
                .parentQuestionId(question.getParentQuestionId())
                .showIfAnswer(parseShowIfAnswer(question.getShowIfAnswer()))
                .conditionRules(parseConditionRules(question.getConditionRules()))
                .maxImages(question.getMaxImages())
                .options(options)
                .build();
    }

    private List<TemplateOptionResponse> toSortedOptionResponses(List<FormQuestionOption> options) {
        if (options == null || options.isEmpty()) {
            return List.of();
        }
        return options.stream()
                .sorted(OPTION_COMPARATOR)
                .map(this::toOptionResponse)
                .toList();
    }

    private TemplateOptionResponse toOptionResponse(FormQuestionOption option) {
        return TemplateOptionResponse.builder()
                .id(option.getOptionId())
                .optionValue(option.getOptionValue())
                .optionLabel(option.getOptionLabel())
                .triggerImageUpload(Boolean.TRUE.equals(option.getTriggerImageUpload()))
                .order(option.getDisplayOrder())
                .build();
    }

    private List<FormQuestionOption> buildOptionEntities(String questionId, List<QuestionOptionRequest> optionRequests) {
        List<FormQuestionOption> entities = new ArrayList<>(optionRequests.size());
        Set<String> seenOptionIds = new HashSet<>();
        Set<String> seenOptionValues = new HashSet<>();

        for (int i = 0; i < optionRequests.size(); i++) {
            QuestionOptionRequest optReq = optionRequests.get(i);
            if (optReq == null) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "Option không được null");
            }
            String optionId = resolveOrGenerateId(optReq.getId(), "opt-", "options[" + i + "].id");
            if (!seenOptionIds.add(optionId)) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT, "Trùng option id: " + optionId);
            }
            String optionValue = normalizeRequiredText(optReq.getOptionValue(), "options[" + i + "].option_value", 150);
            if (!seenOptionValues.add(optionValue)) {
                throw new AppException(ErrorCode.SLIDE_CONFLICT,
                        "Trùng option_value trong cùng câu hỏi: " + optionValue);
            }
            String optionLabel = normalizeRequiredText(optReq.getOptionLabel(), "options[" + i + "].option_label", 255);
            boolean triggerImageUpload = parseFlexibleBoolean(
                    optReq.getTriggerImageUpload(), "options[" + i + "].trigger_image_upload", false);
            int order = validateOrder(optReq.getOrder(), i + 1);

            entities.add(FormQuestionOption.builder()
                    .optionId(optionId)
                    .questionId(questionId)
                    .optionValue(optionValue)
                    .optionLabel(optionLabel)
                    .triggerImageUpload(triggerImageUpload)
                    .displayOrder(order)
                    .build());
        }
        return entities;
    }

    private String requireNonBlankId(String rawId, String resourceLabel) {
        if (rawId == null || rawId.isBlank()) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND, "Không tìm thấy " + resourceLabel);
        }
        return rawId.trim();
    }

    private String resolveOrGenerateId(String rawId, String prefix, String fieldName) {
        if (rawId == null || rawId.isBlank()) {
            return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        }
        String trimmed = rawId.trim();
        if (trimmed.length() > 100) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Trường " + fieldName + " vượt quá 100 ký tự");
        }
        return trimmed;
    }

    private String normalizeRequiredText(String raw, String fieldName, int maxLength) {
        if (raw == null || raw.isBlank()) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Trường " + fieldName + " không được để trống");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLength) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Trường " + fieldName + " vượt quá " + maxLength + " ký tự");
        }
        return trimmed;
    }

    private String normalizeOptionalText(String raw, String fieldName, int maxLength) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Trường " + fieldName + " vượt quá " + maxLength + " ký tự");
        }
        return trimmed;
    }

    private String trimToNullPreserveBlank(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String parseMedicalRecordType(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "medical_record_type chỉ chấp nhận CAP hoặc MAN");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!VALID_RECORD_TYPES.contains(normalized)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "medical_record_type chỉ chấp nhận CAP hoặc MAN");
        }
        return normalized;
    }

    private String parseFilledBy(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "filled_by chỉ chấp nhận patient, doctor hoặc patdoc");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (!VALID_FILLED_BY.contains(normalized)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "filled_by chỉ chấp nhận patient, doctor hoặc patdoc");
        }
        return normalized;
    }

    private String parseQuestionType(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "question_type không hợp lệ");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        if (!VALID_QUESTION_TYPES.contains(normalized)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "question_type chỉ chấp nhận: text, number, date, radio, checkbox, image_upload");
        }
        return normalized;
    }

    private int validateOrder(Integer order, int defaultValue) {
        if (order == null) {
            return defaultValue;
        }
        if (order < 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "order phải >= 0");
        }
        return order;
    }

    private void validateMaxImages(Integer maxImages) {
        if (maxImages != null && maxImages <= 0) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE, "max_images phải > 0");
        }
    }

    private String resolveParentQuestionId(String rawParentId, String selfQuestionId) {
        if (rawParentId == null || rawParentId.isBlank()) {
            return null;
        }
        String trimmed = rawParentId.trim();
        if (trimmed.equals(selfQuestionId)) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "parent_question_id không được trùng chính question_id");
        }
        if (!formQuestionRepository.existsById(trimmed)) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND,
                    "Không tìm thấy câu hỏi cha: " + trimmed);
        }
        return trimmed;
    }

    private boolean parseFlexibleBoolean(Object raw, String fieldName, boolean defaultValue) {
        if (raw == null) {
            return defaultValue;
        }
        if (raw instanceof Boolean b) {
            return b;
        }
        if (raw instanceof Number n) {
            int val = n.intValue();
            if (n.doubleValue() == 1.0) {
                return true;
            }
            if (n.doubleValue() == 0.0) {
                return false;
            }
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Giá trị boolean không hợp lệ cho trường " + fieldName + ": " + val);
        }
        if (raw instanceof String s) {
            String normalized = s.trim().toLowerCase(Locale.ROOT);
            if ("true".equals(normalized) || "1".equals(normalized)) {
                return true;
            }
            if ("false".equals(normalized) || "0".equals(normalized)) {
                return false;
            }
        }
        throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                "Giá trị boolean không hợp lệ cho trường " + fieldName);
    }

    private String serializeShowIfAnswer(Object raw) {
        if (raw == null) {
            return null;
        }
        try {
            if (raw instanceof String str) {
                String trimmed = str.trim();
                if (trimmed.isEmpty()) {
                    return null;
                }
                if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                    JsonNode node = OBJECT_MAPPER.readTree(trimmed);
                    return OBJECT_MAPPER.writeValueAsString(node);
                }
                return OBJECT_MAPPER.writeValueAsString(trimmed);
            }
            return OBJECT_MAPPER.writeValueAsString(raw);
        } catch (JacksonException ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Dữ liệu JSON không hợp lệ cho trường show_if_answer");
        }
    }

    private String serializeConditionRules(Object raw) {
        if (raw == null) {
            return null;
        }
        try {
            if (raw instanceof String str) {
                String trimmed = str.trim();
                if (trimmed.isEmpty()) {
                    return null;
                }
                Object parsed = OBJECT_MAPPER.readValue(trimmed, Object.class);
                if (!(parsed instanceof List<?> || parsed instanceof Map<?, ?>)) {
                    throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                            "condition_rules phải là JSON object hoặc array");
                }
                return OBJECT_MAPPER.writeValueAsString(parsed);
            }
            if (!(raw instanceof List<?> || raw instanceof Map<?, ?>)) {
                throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                        "condition_rules phải là JSON object hoặc array");
            }
            return OBJECT_MAPPER.writeValueAsString(raw);
        } catch (JacksonException ex) {
            throw new AppException(ErrorCode.INVALID_PARAMETER_VALUE,
                    "Dữ liệu JSON không hợp lệ cho trường condition_rules");
        }
    }

    private Object parseShowIfAnswer(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            JsonNode node = OBJECT_MAPPER.readTree(trimmed);
            if (node == null || node.isNull()) {
                return null;
            }
            if (node.isString()) {
                return node.asString();
            }
            if (node.isArray()) {
                List<String> values = new ArrayList<>();
                for (JsonNode element : node) {
                    if (element == null || element.isNull()) {
                        continue;
                    }
                    values.add(element.isString() ? element.asString()
                            : (element.isValueNode() ? element.asString() : element.toString()));
                }
                return List.copyOf(values);
            }
            if (node.isValueNode()) {
                return node.asString();
            }
            return node.toString();
        } catch (JacksonException ex) {
            // Allow plain unquoted strings when test fixtures pass raw values without JSON quotes.
            return trimmed;
        }
    }

    private Object parseConditionRules(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            Object parsed = OBJECT_MAPPER.readValue(trimmed, Object.class);
            if (parsed instanceof List<?> || parsed instanceof Map<?, ?>) {
                return parsed;
            }
            if (parsed instanceof String inner && !inner.isBlank()) {
                Object unwrapped = OBJECT_MAPPER.readValue(inner.trim(), Object.class);
                if (unwrapped instanceof List<?> || unwrapped instanceof Map<?, ?>) {
                    return unwrapped;
                }
            }
            return null;
        } catch (JacksonException ex) {
            log.warn("Unable to parse condition_rules JSON: {}", ex.getMessage());
            return null;
        }
    }
}
