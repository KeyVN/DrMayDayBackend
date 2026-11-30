package com.example.drmayday.features.template.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.template.dto.TemplateQuestionResponse;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.dto.TemplateSectionResponse;
import com.example.drmayday.features.template.service.TemplateService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class TemplateController {

    private final TemplateService templateService;

    public TemplateController(TemplateService templateService) {
        this.templateService = templateService;
    }

    @GetMapping("/templates")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<TemplateResponse>>> getTemplates() {
        return ResponseEntity.ok(BaseResponse.ok(templateService.getTemplates()));
    }

    @GetMapping("/templates/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<TemplateResponse>> getTemplateById(@PathVariable("id") String id) {
        return ResponseEntity.ok(BaseResponse.ok(templateService.getTemplateById(id)));
    }

    @GetMapping("/templates/{id}/sections")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<TemplateSectionResponse>>> getSectionsByTemplateId(
            @PathVariable("id") String id) {
        return ResponseEntity.ok(BaseResponse.ok(templateService.getSectionsByTemplateId(id)));
    }

    @GetMapping("/sections/{id}/questions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<TemplateQuestionResponse>>> getQuestionsBySectionId(
            @PathVariable("id") String id) {
        return ResponseEntity.ok(BaseResponse.ok(templateService.getQuestionsBySectionId(id)));
    }
}
