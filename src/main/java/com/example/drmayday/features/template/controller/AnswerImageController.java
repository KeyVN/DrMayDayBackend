package com.example.drmayday.features.template.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.template.dto.AnswerImageLinkResponse;
import com.example.drmayday.features.template.dto.LinkAnswerImageRequest;
import com.example.drmayday.features.template.service.AnswerImageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/answer-images")
public class AnswerImageController {

    private final AnswerImageService answerImageService;

    public AnswerImageController(AnswerImageService answerImageService) {
        this.answerImageService = answerImageService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<AnswerImageLinkResponse>> linkAnswerImage(
            @Valid @RequestBody LinkAnswerImageRequest request) {
        AnswerImageLinkResponse response = answerImageService.linkAnswerImage(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(response));
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<List<AnswerImageLinkResponse>>> getAnswerImages(
            @RequestParam(value = "medical_record_id", required = false) String medicalRecordId,
            @RequestParam(value = "question_id", required = false) String questionId) {
        return ResponseEntity.ok(BaseResponse.ok(answerImageService.getAnswerImages(medicalRecordId, questionId)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<Void>> unlinkAnswerImage(@PathVariable("id") String id) {
        answerImageService.unlinkAnswerImage(id);
        return ResponseEntity.ok(BaseResponse.success("Gỡ liên kết ảnh câu trả lời thành công", null));
    }
}
