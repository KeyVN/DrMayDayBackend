package com.example.drmayday.features.labrequest.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.labrequest.dto.CreateLabRequestPayload;
import com.example.drmayday.features.labrequest.dto.LabRequestItemResultResponse;
import com.example.drmayday.features.labrequest.dto.LabRequestRecordResponse;
import com.example.drmayday.features.labrequest.dto.UpdateLabResultRequest;
import com.example.drmayday.features.labrequest.service.LabRequestService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/lab-requests")
public class LabRequestController {

    private final LabRequestService labRequestService;

    public LabRequestController(LabRequestService labRequestService) {
        this.labRequestService = labRequestService;
    }

    /** LAB01 - Creates a free-form lab request with items for an active medical record. */
    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<LabRequestRecordResponse>> createLabRequest(
            @Valid @RequestBody CreateLabRequestPayload request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created(labRequestService.createLabRequest(request)));
    }

    /** LAB02 - Lists lab requests and nested item results for a medical record. */
    @GetMapping("/medical-record/{medical_record_id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<BaseResponse<List<LabRequestRecordResponse>>> getLabRequestsByMedicalRecord(
            @PathVariable("medical_record_id") String medicalRecordId) {
        return ResponseEntity.ok(BaseResponse.ok(labRequestService.getLabRequestsByMedicalRecord(medicalRecordId)));
    }

    /** Records or updates the result of a lab request item and emits LabResultRecordedEvent. */
    @PutMapping("/items/{id}/result")
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<LabRequestItemResultResponse>> updateLabResult(
            @PathVariable("id") String itemId,
            @Valid @RequestBody UpdateLabResultRequest request) {
        return ResponseEntity.ok(BaseResponse.ok(labRequestService.updateLabResult(itemId, request)));
    }
}
