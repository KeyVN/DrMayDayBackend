package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.medicalrecord.dto.*;
import com.example.drmayday.features.medicalrecord.service.MedicalRecordService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/v1")
public class MedicalRecordController {

    private final MedicalRecordService service;

    public MedicalRecordController(MedicalRecordService service) {
        this.service = service;
    }

    /**
     * MEDICAL_RECORDS_LIST_MEDICAL_RECORDS - Returns a paginated medical-record list with optional patient, record-type, and status filters.
     *
     * @param patientId Optional patient identifier
     * @param loaiBenhAn Optional CAP or MAN record type
     * @param trangThai Optional record status
     * @param page Requested page number
     * @param size Maximum number of records per page
     * @return The filtered page of medical records
     */
    @GetMapping("/medical-records")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public ResponseEntity<BaseResponse<MedicalRecordPageResponse>> listMedicalRecords(
            @RequestParam(name = "patient_id", required = false) String patientId,
            @RequestParam(name = "record_type", required = false) String loaiBenhAn,
            @RequestParam(name = "status", required = false) String trangThai,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<MedicalRecordResponse> result = service.listMedicalRecords(patientId, loaiBenhAn, trangThai, page, size);
        return ResponseEntity.ok(BaseResponse.ok(MedicalRecordPageResponse.from(result)));
    }

    /**
     * MEDICAL_RECORDS_GET_MEDICAL_RECORD - Returns the medical-record fields, CAP or MAN subtype, diagnosis, personal history, allergy context, and the applicable previous-episodes or infection-status context.
     *
     * @param id Medical-record identifier
     * @return The medical record with its subtype and associated clinical contexts
     */
    @GetMapping("/medical-records/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','PATIENT')")
    public ResponseEntity<BaseResponse<MedicalRecordDetailResponse>> getMedicalRecord(
            @PathVariable String id) {
        return ResponseEntity.ok(BaseResponse.ok(service.getMedicalRecord(id)));
    }

    /**
     * MEDICAL_RECORDS_UPDATE_MEDICAL_RECORD - Updates administrative and care-direction fields on the medical-record record without changing its clinical subtype data.
     *
     * @param id Medical-record identifier
     * @param req Administrative and care-direction fields to update
     * @return The updated medical record
     */
    @PutMapping("/medical-records/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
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
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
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
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public ResponseEntity<BaseResponse<SelfHistoryResponse>> upsertSelfHistory(
            @Valid @RequestBody UpsertSelfHistoryRequest req) {
        SelfHistoryResponse response = service.upsertSelfHistory(req);
        if (response.isCreated()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(BaseResponse.created(response));
        }
        return ResponseEntity.ok(BaseResponse.ok(response));
    }
}
