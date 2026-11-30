package com.example.drmayday.features.template.service.impl;

import com.example.drmayday.common.exception.AppException;
import com.example.drmayday.common.exception.ErrorCode;
import com.example.drmayday.entity.FormQuestion;
import com.example.drmayday.entity.FormQuestionOption;
import com.example.drmayday.entity.FormSection;
import com.example.drmayday.entity.FormTemplate;
import com.example.drmayday.features.template.dto.TemplateOptionResponse;
import com.example.drmayday.features.template.dto.TemplateQuestionResponse;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.dto.TemplateSectionResponse;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class TemplateServiceImpl implements TemplateService {

    private static final Logger log = LoggerFactory.getLogger(TemplateServiceImpl.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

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
        List<FormTemplate> templates = formTemplateRepository.findByActiveTrueOrderByTemplateIdAsc();
        if (templates.isEmpty()) {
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

    @Override
    public TemplateResponse getTemplateById(String templateId) {
        if (templateId == null || templateId.isBlank()) {
            throw new AppException(ErrorCode.SLIDE_NOT_FOUND, "Không tìm thấy biểu mẫu");
        }
        String normalizedId = templateId.trim();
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
                .map(section -> TemplateSectionResponse.builder()
                        .id(section.getSectionId())
                        .templateId(section.getTemplateId())
                        .title(section.getTitle())
                        .description(section.getDescription())
                        .filledBy(section.getFilledBy())
                        .order(section.getDisplayOrder())
                        .isRequired(Boolean.TRUE.equals(section.getRequired()))
                        .questions(questionsBySectionId.getOrDefault(section.getSectionId(), List.of()))
                        .build())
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
                .map(question -> TemplateQuestionResponse.builder()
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
                        .options(optionsByQuestionId.getOrDefault(question.getQuestionId(), List.of()))
                        .build())
                .toList();
    }

    private TemplateResponse toTemplateResponse(FormTemplate template, List<TemplateSectionResponse> sections) {
        return TemplateResponse.builder()
                .id(template.getTemplateId())
                .name(template.getName())
                .description(template.getDescription())
                .version(template.getVersion())
                .isActive(Boolean.TRUE.equals(template.getActive()))
                .sections(sections)
                .build();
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
