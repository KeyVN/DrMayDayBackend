package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.MedicalRecordService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class MedicalRecordController {

    private final MedicalRecordService service;

    public MedicalRecordController(MedicalRecordService service) {
        this.service = service;
    }

    /** MEDREC01 - Lists active classification questions and options for template routing. */
    @GetMapping("/medical-records/classify-questions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<ClassifyQuestionResponse>>> getClassifyQuestions() {
        return ResponseEntity.ok(BaseResponse.ok(service.getClassifyQuestions()));
    }

    /** MEDREC02 - Resolves the recommended FormTemplate based on classification answers. */
    @PostMapping("/medical-records/classify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<ClassifyTemplateResponse>> classifyTemplate(
            @Valid @RequestBody ClassifyTemplateRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(service.classifyTemplate(request)));
    }

    /** MEDREC03 - Creates a dynamic medical record, initializes CAP/MAN subtype bridge, and claims draft answer images. */
    @PostMapping("/medical-records")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<SlideMedicalRecordDetailResponse>> createSlideMedicalRecord(
            @Valid @RequestBody SlideCreateMedicalRecordRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(service.createSlideMedicalRecord(request)));
    }

    /** MEDREC13 - Lists paginated medical record summaries for the authenticated patient. */
    @GetMapping("/medical-records/my-records")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN')")
    public ResponseEntity<BaseResponse<SlidePaginatedResponse<SlideMedicalRecordSummaryResponse>>> getMyRecords(
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "limit", required = false) Integer limit,
            @RequestParam(name = "size", required = false) Integer size) {
        int resolvedLimit = limit != null ? limit : (size != null ? size : 20);
        return ResponseEntity.ok(BaseResponse.ok(service.getMySlideMedicalRecords(status, page, resolvedLimit)));
    }

    /** MEDREC04 / MEDREC13 - Lists paginated medical record summaries for doctor queue and patient history lookup. */
    @GetMapping("/medical-records")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','BAC_SI')")
    public ResponseEntity<BaseResponse<SlidePaginatedResponse<SlideMedicalRecordSummaryResponse>>> listMedicalRecords(
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "patient_id", required = false) String patientId,
            @RequestParam(name = "assigned_doctor_id", required = false) String assignedDoctorId,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "limit", required = false) Integer limit,
            @RequestParam(name = "size", required = false) Integer size) {
        int resolvedLimit = limit != null ? limit : (size != null ? size : 10);
        return ResponseEntity.ok(BaseResponse.ok(
                service.listSlideMedicalRecords(status, patientId, assignedDoctorId, page, resolvedLimit)));
    }

    /** MEDREC06 - Returns summary metadata for a medical record. */
    @GetMapping("/medical-records/{id}/summary")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<SlideMedicalRecordSummaryResponse>> getMedicalRecordSummary(
            @PathVariable String id) {
        return ResponseEntity.ok(BaseResponse.ok(service.getSlideMedicalRecordSummary(id)));
    }

    /** MEDREC05 / MEDREC08 - Returns full Slide medical record detail with embedded 4-tier template and answers. */
    @GetMapping("/medical-records/{id}")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<SlideMedicalRecordDetailResponse>> getMedicalRecord(
            @PathVariable String id) {
        return ResponseEntity.ok(BaseResponse.ok(service.getSlideMedicalRecordDetail(id)));
    }

    /** MEDREC10 - Upserts dynamic form answers on an active medical record with role-section enforcement. */
    @PutMapping("/medical-records/{id}/answers")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<SlideMedicalRecordDetailResponse>> upsertMedicalRecordAnswers(
            @PathVariable String id,
            @Valid @RequestBody SlideUpsertAnswersRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(service.upsertSlideAnswers(id, request)));
    }

    /** MEDREC07 - Atomically claims a pending medical record for the authenticated doctor and bridges initial MedicalVisit. */
    @PostMapping("/medical-records/{id}/claim")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<SlideMedicalRecordSummaryResponse>> claimMedicalRecord(
            @PathVariable String id) {
        return ResponseEntity.ok(BaseResponse.ok(service.claimSlideMedicalRecord(id)));
    }

    /** MEDREC11 - Closes or cancels an in-progress medical record by the assigned doctor and syncs instructions. */
    @PostMapping("/medical-records/{id}/close")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<SlideMedicalRecordDetailResponse>> closeMedicalRecord(
            @PathVariable String id,
            @Valid @RequestBody SlideCloseMedicalRecordRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(service.closeSlideMedicalRecord(id, request)));
    }

    /**
     * MEDICAL_RECORDS_UPDATE_MEDICAL_RECORD - Updates administrative and care-direction fields on the medical-record record without changing its clinical subtype data.
     *
     * @param id Medical-record identifier
     * @param req Administrative and care-direction fields to update
     * @return The updated medical record
     */
    @PutMapping("/medical-records/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','BAC_SI')")
    public ResponseEntity<BaseResponse<MedicalRecordResponse>> updateMedicalRecord(
            @PathVariable String id,
            @Valid @RequestBody UpdateMedicalRecordRequest req) {
        return ResponseEntity.ok(BaseResponse.ok(service.updateMedicalRecord(id, req)));
    }

    /**
     * MEDICAL_RECORDS_DELETE_MEDICAL_RECORD - Deletes a medical record only when it has no dependent data such as exams, prescriptions, or files restricted by foreign keys.
     *
     * @param id Medical-record identifier
     * @return A success response with no data
     */
    @DeleteMapping("/medical-records/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','BAC_SI')")
    public ResponseEntity<BaseResponse<Void>> deleteMedicalRecord(@PathVariable String id) {
        service.deleteMedicalRecord(id);
        return ResponseEntity.ok(BaseResponse.ok());
    }

    /**
     * MEDICAL_RECORDS_UPSERT_SELF_HISTORY - Creates or updates a patient's record-level history, including atopic, thyroid, autoimmune, allergy, anaphylaxis, chronic infection, and other disease history.
     *
     * @param req Patient history fields to create or update
     * @return The saved history and whether it was newly created
     */
    @PutMapping({"/self-history", "/medical-records/self-history"})
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','BAC_SI')")
    public ResponseEntity<BaseResponse<SelfHistoryResponse>> upsertSelfHistory(
            @Valid @RequestBody UpsertSelfHistoryRequest req) {
        SelfHistoryResponse response = service.upsertSelfHistory(req);
        if (response.isCreated()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.created(response));
        }
        return ResponseEntity.ok(BaseResponse.ok(response));
    }
}
