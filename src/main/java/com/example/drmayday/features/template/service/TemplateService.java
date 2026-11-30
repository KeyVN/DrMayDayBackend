package com.example.drmayday.features.template.service;

import com.example.drmayday.features.template.dto.TemplateQuestionResponse;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.dto.TemplateSectionResponse;

import java.util.List;

public interface TemplateService {

    List<TemplateResponse> getTemplates();

    TemplateResponse getTemplateById(String templateId);

    List<TemplateSectionResponse> getSectionsByTemplateId(String templateId);

    List<TemplateQuestionResponse> getQuestionsBySectionId(String sectionId);
}
