package com.example.drmayday.features.medicalrecord.controller;

import com.example.drmayday.common.dto.BaseResponse;
import com.example.drmayday.features.medicalrecord.dto.AddVitalSignsRequest;
import com.example.drmayday.features.medicalrecord.dto.VitalSignsResponse;
import com.example.drmayday.features.medicalrecord.service.VitalSignsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/vital-signs")
public class VitalSignsController {

    private final VitalSignsService vitalSignsService;

    public VitalSignsController(VitalSignsService vitalSignsService) {
        this.vitalSignsService = vitalSignsService;
    }

    /**
     * MEDICAL_RECORDS_ADD_VITAL_SIGNS - Adds an exam-linked measurement of vital signs and physical-organ findings for CAP monitoring or MAN examination.
     *
     * @param req Measurement time, vital-sign values, and physical-organ findings
     * @return The newly created vital-signs entry
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<VitalSignsResponse>> addVitalSigns(
            @Valid @RequestBody AddVitalSignsRequest req) {
        VitalSignsResponse data = vitalSignsService.addVitalSigns(req);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.created("Thêm dấu hiệu sinh tồn thành công", data));
    }

    /**
     * MEDICAL_RECORDS_GET_LIST_VITAL_SIGNS - Returns vital-signs and physical-examination entries for an exam, ordered by measurement time.
     *
     * @param exam_id Optional exam identifier used to filter the entries
     * @return The matching vital-signs entries
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('PATIENT','BENH_NHAN','DOCTOR','BAC_SI','ADMIN')")
    public ResponseEntity<BaseResponse<List<VitalSignsResponse>>> getListVitalSigns(
            @RequestParam(required = false) String exam_id) {
        List<VitalSignsResponse> data = vitalSignsService.getListVitalSigns(exam_id);
        return ResponseEntity.ok(BaseResponse.success("Thành công", data));
    }
}
