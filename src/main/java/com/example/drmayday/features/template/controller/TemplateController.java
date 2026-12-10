package com.example.drmayday.features.template.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.template.dto.CreateQuestionRequest;
import com.example.drmayday.features.template.dto.CreateSectionRequest;
import com.example.drmayday.features.template.dto.CreateTemplateRequest;
import com.example.drmayday.features.template.dto.TemplateQuestionResponse;
import com.example.drmayday.features.template.dto.TemplateResponse;
import com.example.drmayday.features.template.dto.TemplateSectionResponse;
import com.example.drmayday.features.template.dto.UpdateQuestionRequest;
import com.example.drmayday.features.template.dto.UpdateSectionRequest;
import com.example.drmayday.features.template.dto.UpdateTemplateRequest;
import com.example.drmayday.features.template.service.TemplateService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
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

    @GetMapping("/templates/all")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<TemplateResponse>>> getAllTemplates() {
        return ResponseEntity.ok(BaseResponse.ok(templateService.getAllTemplates()));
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

    @PostMapping("/templates")
    @PreAuthorize("hasAnyRole('ADMIN', 'BAC_SI', 'DOCTOR')")
    public ResponseEntity<BaseResponse<TemplateResponse>> createTemplate(
            @Valid @RequestBody CreateTemplateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(templateService.createTemplate(request)));
    }

    @PutMapping("/templates/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'BAC_SI', 'DOCTOR')")
    public ResponseEntity<BaseResponse<TemplateResponse>> updateTemplate(
            @PathVariable("id") String id,
            @Valid @RequestBody UpdateTemplateRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(templateService.updateTemplate(id, request)));
    }

    @DeleteMapping("/templates/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'BAC_SI', 'DOCTOR')")
    public ResponseEntity<BaseResponse<Void>> deleteTemplate(@PathVariable("id") String id) {
        templateService.deleteTemplate(id);
        return ResponseEntity.ok(BaseResponse.success("Xóa biểu mẫu thành công", null));
    }

    @PostMapping("/templates/{template_id}/sections")
    @PreAuthorize("hasAnyRole('ADMIN', 'BAC_SI', 'DOCTOR')")
    public ResponseEntity<BaseResponse<TemplateSectionResponse>> createSection(
            @PathVariable("template_id") String templateId,
            @Valid @RequestBody CreateSectionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(templateService.createSection(templateId, request)));
    }

    @PutMapping("/templates/sections/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'BAC_SI', 'DOCTOR')")
    public ResponseEntity<BaseResponse<TemplateSectionResponse>> updateSection(
            @PathVariable("id") String id,
            @Valid @RequestBody UpdateSectionRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(templateService.updateSection(id, request)));
    }

    @DeleteMapping("/templates/sections/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'BAC_SI', 'DOCTOR')")
    public ResponseEntity<BaseResponse<Void>> deleteSection(@PathVariable("id") String id) {
        templateService.deleteSection(id);
        return ResponseEntity.ok(BaseResponse.success("Xóa phần biểu mẫu thành công", null));
    }

    @PostMapping("/templates/sections/{section_id}/questions")
    @PreAuthorize("hasAnyRole('ADMIN', 'BAC_SI', 'DOCTOR')")
    public ResponseEntity<BaseResponse<TemplateQuestionResponse>> createQuestion(
            @PathVariable("section_id") String sectionId,
            @Valid @RequestBody CreateQuestionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(templateService.createQuestion(sectionId, request)));
    }

    @PutMapping("/templates/questions/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'BAC_SI', 'DOCTOR')")
    public ResponseEntity<BaseResponse<TemplateQuestionResponse>> updateQuestion(
            @PathVariable("id") String id,
            @Valid @RequestBody UpdateQuestionRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(templateService.updateQuestion(id, request)));
    }

    @DeleteMapping("/templates/questions/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'BAC_SI', 'DOCTOR')")
    public ResponseEntity<BaseResponse<Void>> deleteQuestion(@PathVariable("id") String id) {
        templateService.deleteQuestion(id);
        return ResponseEntity.ok(BaseResponse.success("Xóa câu hỏi thành công", null));
    }
}
