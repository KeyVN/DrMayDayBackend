package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.ExamService;
import com.example.drmayday.features.medicalrecord.service.PromsService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/v1/exams")
public class ExamController {
    private final ExamService examService;
    private final PromsService promsService;

    public ExamController(ExamService examService) {
        this(examService, null);
    }

    @Autowired
    public ExamController(ExamService examService, PromsService promsService) {
        this.examService = examService;
        this.promsService = promsService;
    }

    /**
     * MEDICAL_RECORDS_CREATE_EXAM - Creates an exam under a medical record and initializes the matching empty CAP or MAN exam subtype.
     *
     * @param request Exam details, including the parent medical-record identifier
     * @return The newly created exam
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<ExamResponse>> createExam(@Valid @RequestBody CreateExamRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.created(examService.createExam(request)));
    }

    /**
     * MEDICAL_RECORDS_GET_LIST_EXAMS - Returns all exam summaries for a medical record, ordered by visit number or exam date, or a page when pagination parameters are supplied.
     *
     * @param recordId Medical-record identifier
     * @param page Optional requested page number
     * @param pageSize Optional maximum number of exams per page
     * @return The exam summaries, either as a complete list or a page of results
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<?>> getListExams(
            @RequestParam("record_id") Long recordId,
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "page_size", required = false) Integer pageSize) {
        if (page == null && pageSize == null) {
            return ResponseEntity.ok(BaseResponse.ok(examService.getListExams(recordId)));
        }
        Page<ExamSummaryResponse> result = examService.getListExams(
                recordId, page != null ? page : 1, pageSize != null ? pageSize : 20);
        return ResponseEntity.ok(BaseResponse.ok(result.getContent()));
    }

    /**
     * MEDICAL_RECORDS_GET_EXAM_DETAILS - Returns general exam information together with the CAP or MAN subtype data for the requested exam.
     *
     * @param examId Exam identifier
     * @return The exam and its type-specific clinical details
     */
    @GetMapping("/{exam_id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<ExamDetailResponse>> getExamDetails(@PathVariable("exam_id") Long examId) {
        return ResponseEntity.ok(BaseResponse.ok(examService.getExamDetails(examId)));
    }

    /**
     * MEDICAL_RECORDS_UPDATE_EXAM - Updates general exam fields such as fever, temperature, serum collection, follow-up date, visit summary, next-visit plan, and instructions.
     *
     * @param examId Exam identifier
     * @param request General exam fields to update
     * @return The updated exam
     */
    @PutMapping("/{exam_id}")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<ExamResponse>> updateExam(
            @PathVariable("exam_id") Long examId,
            @Valid @RequestBody UpdateExamRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(examService.updateExam(examId, request)));
    }

    /**
     * MEDICAL_RECORDS_GET_EXAM_PROMS - Returns the latest PROMs scores (UCT, AECT, ACT legacy, DLQI, CU-Q2oL) for the requested exam.
     *
     * @param examId Exam identifier
     * @return The latest PROMs result or an empty payload when unavailable
     */
    @GetMapping("/{exam_id}/proms")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<PromsResultResponse>> getExamProms(@PathVariable("exam_id") Long examId) {
        return ResponseEntity.ok(BaseResponse.ok(promsService.getExamProms(examId)));
    }

    /**
     * MEDICAL_RECORDS_UPSERT_EXAM_PROMS - Creates or partially updates PROMs scores for a chronic (MAN) exam.
     *
     * @param examId Exam identifier
     * @param request PROMs score updates (omitted fields are preserved; explicit nulls clear those scores)
     * @return The persisted PROMs result
     */
    @PutMapping("/{exam_id}/proms")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<PromsResultResponse>> upsertExamProms(
            @PathVariable("exam_id") Long examId,
            @RequestBody UpsertPromsRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(promsService.upsertExamProms(examId, request)));
    }
}
