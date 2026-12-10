package com.example.drmayday.features.template.service;

import com.example.drmayday.features.template.dto.CreateQuestionRequest;
import com.example.drmayday.features.template.dto.CreateSectionRequest;
import com.example.drmayday.features.template.dto.CreateTemplateRequest;
import com.example.drmayday.features.template.dto.TemplateQuestionResponse;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.dto.TemplateSectionResponse;
import com.example.drmayday.features.template.dto.UpdateQuestionRequest;
import com.example.drmayday.features.template.dto.UpdateSectionRequest;
import com.example.drmayday.features.template.dto.UpdateTemplateRequest;

import java.util.List;

public interface TemplateService {

    List<TemplateResponse> getTemplates();

    List<TemplateResponse> getAllTemplates();

    TemplateResponse getTemplateById(String templateId);

    List<TemplateSectionResponse> getSectionsByTemplateId(String templateId);

    List<TemplateQuestionResponse> getQuestionsBySectionId(String sectionId);

    TemplateResponse createTemplate(CreateTemplateRequest request);

    TemplateResponse updateTemplate(String templateId, UpdateTemplateRequest request);

    void deleteTemplate(String templateId);

    TemplateSectionResponse createSection(String templateId, CreateSectionRequest request);

    TemplateSectionResponse updateSection(String sectionId, UpdateSectionRequest request);

    void deleteSection(String sectionId);

    TemplateQuestionResponse createQuestion(String sectionId, CreateQuestionRequest request);

    TemplateQuestionResponse updateQuestion(String questionId, UpdateQuestionRequest request);

    void deleteQuestion(String questionId);
}
