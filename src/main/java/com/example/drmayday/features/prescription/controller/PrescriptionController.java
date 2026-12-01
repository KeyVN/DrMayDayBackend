package com.example.drmayday.features.prescription.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.prescription.dto.CreatePrescriptionRequest;
import com.example.drmayday.features.prescription.dto.PrescriptionResponse;
import com.example.drmayday.features.prescription.dto.StopMedicationResponse;
import com.example.drmayday.features.prescription.dto.UpdatePrescriptionRequest;
import com.example.drmayday.features.prescription.dto.UpsertStopMedicationRequest;
import com.example.drmayday.features.prescription.service.PrescriptionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

/**
 * Prescription management and medication discontinuation instructions.
 */
@RestController
@RequestMapping("/api/v1")
public class PrescriptionController {

    private final PrescriptionService prescriptionService;

    public PrescriptionController(PrescriptionService prescriptionService) {
        this.prescriptionService = prescriptionService;
    }

    /** PRESCRIPTIONS_CREATE_PRESCRIPTIONS - Creates a prescription with one or more medication items. */
    @PostMapping("/prescriptions")
    @PreAuthorize("hasAnyRole('ADMIN','BAC_SI')")
    public ResponseEntity<BaseResponse<PrescriptionResponse>> createPrescription(
            @Valid @RequestBody CreatePrescriptionRequest req) {
        PrescriptionResponse data = prescriptionService.createPrescription(req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created("Kê đơn thuốc thành công", data));
    }

    /** PRESCRIPTIONS_GET_PRESCRIPTIONS - Lists prescriptions filtered by record, status, date range, and page. */
    @GetMapping("/prescriptions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<PrescriptionResponse>>> getPrescriptions(
            @RequestParam(name = "record_id", required = false) Long recordId,
            @RequestParam(name = "prescription_status", required = false) String status,
            @RequestParam(name = "prescribed_from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate prescribedFrom,
            @RequestParam(name = "prescribed_to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate prescribedTo,
            @RequestParam(name = "page", required = false) Integer page,
            @RequestParam(name = "page_size", required = false) Integer pageSize) {
        return ResponseEntity.ok(BaseResponse.ok(prescriptionService.getPrescriptions(
                recordId, status, prescribedFrom, prescribedTo, page, pageSize)));
    }

    /** PRESCRIPTIONS_UPDATE_PRESCRIPTION - Updates prescription fields and optionally replaces its items. */
    @PutMapping("/prescriptions/{prescription_id}")
    @PreAuthorize("hasAnyRole('ADMIN','BAC_SI')")
    public ResponseEntity<BaseResponse<PrescriptionResponse>> updatePrescription(
            @PathVariable("prescription_id") Long id,
            @Valid @RequestBody UpdatePrescriptionRequest req) {
        PrescriptionResponse data = prescriptionService.updatePrescription(id, req);
        return ResponseEntity.ok(BaseResponse.success("Cập nhật đơn thuốc thành công", data));
    }

    /** PRESCRIPTIONS_UPSERT_STOP_MEDICATION - Replaces the stop-medication instruction list for a prescription. */
    @PutMapping("/stop-instructions")
    @PreAuthorize("hasAnyRole('ADMIN','BAC_SI')")
    public ResponseEntity<BaseResponse<StopMedicationResponse>> upsertStopMedication(
            @Valid @RequestBody UpsertStopMedicationRequest req) {
        StopMedicationResponse data = prescriptionService.upsertStopMedication(req);
        return ResponseEntity.ok(BaseResponse.success("Cập nhật chỉ dẫn ngừng thuốc thành công", data));
    }

    /** PRESCRIPTIONS_GET_STOP_MEDICATION - Gets the stop-medication instructions for a prescription. */
    @GetMapping("/stop-instructions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<StopMedicationResponse>> getStopMedication(
            @RequestParam(name = "prescription_id", required = false) Long prescriptionId) {
        return ResponseEntity.ok(BaseResponse.ok(prescriptionService.getStopMedication(prescriptionId)));
    }
}
