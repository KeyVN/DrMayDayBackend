package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.medicalrecord.dto.CreateMedicalRecordRequest;
import com.example.drmayday.features.medicalrecord.dto.ExamHistoryResponse;
import com.example.drmayday.features.medicalrecord.dto.MedicalRecordResponse;
import com.example.drmayday.features.medicalrecord.service.MedicalRecordService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/patients")
public class PatientMedicalRecordController {
    private final MedicalRecordService medicalRecordService;

    public PatientMedicalRecordController(MedicalRecordService medicalRecordService) {
        this.medicalRecordService = medicalRecordService;
    }

    /**
     * MEDICAL_RECORDS_CREATE_MEDICAL_RECORD - Creates a patient medical record, derives its CAP or MAN type using the six-week classification threshold, and initializes the matching empty subtype.
     *
     * @param patientId Identifier of the patient who owns the record
     * @param request Medical-record details and classification data
     * @return The newly created medical record
     */
    @PostMapping("/{patient_id}/medical-records")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<MedicalRecordResponse>> createMedicalRecord(
            @PathVariable("patient_id") Long patientId,
            @Valid @RequestBody CreateMedicalRecordRequest request) {
        request.setPatientId(patientId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(medicalRecordService.createMedicalRecord(request)));
    }

    /**
     * MEDICAL_RECORDS_GET_PATIENT_RECORD_HISTORY - Returns the exam history associated with the specified patient.
     *
     * @param patientId Patient identifier
     * @return The patient's exam-history entries
     */
    @GetMapping("/{patient_id}/medical-records/history")
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<List<ExamHistoryResponse>>> getPatientRecordHistory(
            @PathVariable("patient_id") String patientId) {
        return ResponseEntity.ok(BaseResponse.ok(medicalRecordService.getPatientRecordHistory(patientId)));
    }
}
