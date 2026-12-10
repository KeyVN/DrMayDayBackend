package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.medicalrecord.dto.AcuteExamFindingsResponse;
import com.example.drmayday.features.medicalrecord.dto.ChronicExamFindingsResponse;
import com.example.drmayday.features.medicalrecord.dto.UpsertAcuteExamFindingsRequest;
import com.example.drmayday.features.medicalrecord.dto.UpsertChronicExamFindingsRequest;
import com.example.drmayday.features.medicalrecord.service.ExamFindingsService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ExamFindingsController {

    private final ExamFindingsService examFindingsService;

    public ExamFindingsController(ExamFindingsService examFindingsService) {
        this.examFindingsService = examFindingsService;
    }

    /**
     * MEDICAL_RECORDS_UPSERT_ACUTE_EXAM_FINDINGS - Creates or updates CAP exam findings covering skin and mucosal, respiratory, circulatory, and digestive symptoms, wheals, and vomiting frequency.
     *
     * @param req CAP clinical findings for the exam
     * @return The saved acute exam findings
     */
    @PutMapping("/acute-exam-findings")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<AcuteExamFindingsResponse>> upsertAcuteExamFindings(
            @Valid @RequestBody UpsertAcuteExamFindingsRequest req) {
        AcuteExamFindingsResponse data = examFindingsService.upsertAcuteExamFindings(req);
        return ResponseEntity.ok(BaseResponse.success("Cập nhật triệu chứng phiên khám cấp thành công", data));
    }

    /**
     * MEDICAL_RECORDS_UPSERT_CHRONIC_EXAM_FINDINGS - Creates or updates MAN exam findings covering wheal characteristics, angioedema sites, the physician-entered AAS7 score, and the follow-up diagnosis.
     *
     * @param req MAN clinical findings for the exam
     * @return The saved chronic exam findings
     */
    @PutMapping("/chronic-exam-findings")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<ChronicExamFindingsResponse>> upsertChronicExamFindings(
            @Valid @RequestBody UpsertChronicExamFindingsRequest req) {
        ChronicExamFindingsResponse data = examFindingsService.upsertChronicExamFindings(req);
        return ResponseEntity.ok(BaseResponse.success("Cập nhật triệu chứng phiên khám mạn thành công", data));
    }
}
